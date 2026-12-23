package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.telemetry.application.PublicadorDeTelemetria;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import com.promethea.atlas.waypoint.telemetry.infrastructure.rest.FlotaDePrueba.Dispositivo;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * Cada código de respuesta de {@code /ingesta/osmand}, con Postgres real y el publicador de Kafka
 * simulado: lo que se prueba aquí es qué se acepta, no el viaje por el broker (eso lo hace {@code
 * IngestaHttpPuntaAPuntaTests}).
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class IngestaHttpControllerTests {

    private static final String IMEI = "490154203237518";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @MockitoBean PublicadorDeTelemetria publicador;

    private WebTestClient dispositivoClient;
    private Dispositivo dispositivo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        reset(publicador);
        when(publicador.publicar(any(), any())).thenReturn(Mono.empty());
        dispositivoClient = FlotaDePrueba.sinJwt(client);
        dispositivo = FlotaDePrueba.completo(client, IMEI, "ABC-001");
    }

    private static long ahora() {
        return Instant.now().getEpochSecond();
    }

    private WebTestClient.ResponseSpec get(String consulta) {
        return dispositivoClient.get().uri("/ingesta/osmand?" + consulta).exchange();
    }

    private String basico(String token) {
        return "id=" + IMEI + "&lat=-12.05&lon=-77.04&timestamp=" + ahora() + "&token=" + token;
    }

    @Test
    void getConTokenAceptaYPublicaConLasUnidadesDelContrato() {
        get(basico(dispositivo.token()) + "&speed=10&bearing=450&accuracy=12&altitude=2300&batt=81")
                .expectStatus()
                .isOk()
                .expectBody()
                .isEmpty();

        ArgumentCaptor<LecturaDeDispositivo> lectura =
                ArgumentCaptor.forClass(LecturaDeDispositivo.class);
        verify(publicador).publicar(eq(dispositivo.vehicleId()), lectura.capture());
        assertThat(lectura.getValue().lat()).isEqualTo(-12.05);
        assertThat(lectura.getValue().speedKmh()).isEqualTo(18.52);
        assertThat(lectura.getValue().headingDeg()).isEqualTo(90);
    }

    @Test
    void elTokenTambienViajaEnAuthorizationBearer() {
        dispositivoClient
                .get()
                .uri("/ingesta/osmand?id=" + IMEI + "&lat=1&lon=2")
                .headers(h -> h.setBearerAuth(dispositivo.token()))
                .exchange()
                .expectStatus()
                .isOk();

        verify(publicador).publicar(eq(dispositivo.vehicleId()), any());
    }

    @Test
    void postConFormularioAcepta() {
        dispositivoClient
                .post()
                .uri("/ingesta/osmand?token=" + dispositivo.token())
                .contentType(MediaType.APPLICATION_FORM_URLENCODED)
                .bodyValue("id=" + IMEI + "&lat=-12.05&lon=-77.04&speed=5")
                .exchange()
                .expectStatus()
                .isOk();

        verify(publicador).publicar(eq(dispositivo.vehicleId()), any());
    }

    @Test
    void postConElJsonDeTraccarClientAcepta() {
        String cuerpo =
                """
                {"device_id":"%s","location":{"timestamp":"%s",
                "coords":{"latitude":-12.05,"longitude":-77.04,"speed":10,"heading":90,
                "accuracy":8},"battery":{"level":0.8}}}
                """
                        .formatted(IMEI, Instant.now());

        dispositivoClient
                .post()
                .uri("/ingesta/osmand?token=" + dispositivo.token())
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange()
                .expectStatus()
                .isOk();

        ArgumentCaptor<LecturaDeDispositivo> lectura =
                ArgumentCaptor.forClass(LecturaDeDispositivo.class);
        verify(publicador).publicar(eq(dispositivo.vehicleId()), lectura.capture());
        assertThat(lectura.getValue().speedKmh()).isEqualTo(36.0);
    }

    @Test
    void sinTokenOConUnoQueNoEsDelDispositivoDa401() {
        get("id=" + IMEI + "&lat=1&lon=2").expectStatus().isUnauthorized();
        get(basico("no-es-el-token")).expectStatus().isUnauthorized();

        String deOtro =
                FlotaDePrueba.token(client, FlotaDePrueba.dispositivo(client, "356938035643809"));
        get(basico(deOtro)).expectStatus().isUnauthorized();
        verify(publicador, never()).publicar(any(), any());
    }

    @Test
    void unTokenJwtNoSirveComoTokenDeDispositivo() {
        client.get()
                .uri("/ingesta/osmand?id=" + IMEI + "&lat=1&lon=2")
                .exchange()
                .expectStatus()
                .isUnauthorized();
    }

    @Test
    void regenerarElTokenInvalidaElAnterior() {
        String nuevo = FlotaDePrueba.token(client, dispositivo.id());

        get(basico(dispositivo.token())).expectStatus().isUnauthorized();
        get(basico(nuevo)).expectStatus().isOk();
    }

    @Test
    void unImeiQueNoExisteODeBajaDa404() {
        get("id=999999999999999&lat=1&lon=2&token=" + dispositivo.token())
                .expectStatus()
                .isNotFound();

        FlotaDePrueba.darDeBaja(client, dispositivo.id());
        get(basico(dispositivo.token())).expectStatus().isNotFound();
    }

    @Test
    void unDispositivoSinVehiculoDa409() {
        client.delete()
                .uri("/gps-devices/{id}/vehicle", dispositivo.id())
                .exchange()
                .expectStatus()
                .isOk();

        get(basico(dispositivo.token())).expectStatus().isEqualTo(HttpStatus.CONFLICT);
        verify(publicador, never()).publicar(any(), any());
    }

    @Test
    void losDatosImposiblesDan422() {
        String t = dispositivo.token();
        get("id=" + IMEI + "&lat=95&lon=2&token=" + t).expectStatus().isEqualTo(422);
        get("id=" + IMEI + "&lon=2&token=" + t).expectStatus().isEqualTo(422);
        get("id=" + IMEI + "&lat=abc&lon=2&token=" + t).expectStatus().isEqualTo(422);
        get(basico(t) + "&accuracy=500").expectStatus().isEqualTo(422);
        get("id=" + IMEI + "&lat=1&lon=2&token=" + t + "&timestamp=" + (ahora() + 600))
                .expectStatus()
                .isEqualTo(422);
        dispositivoClient
                .post()
                .uri("/ingesta/osmand?token=" + t)
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{no es json")
                .exchange()
                .expectStatus()
                .isEqualTo(422);

        verify(publicador, never()).publicar(any(), any());
    }

    @Test
    void unaLecturaJustoEnElLimiteDePrecisionPasa() {
        get(basico(dispositivo.token()) + "&accuracy=200").expectStatus().isOk();
        verify(publicador).publicar(any(UUID.class), any());
    }

    @Test
    void traccarSinSecretoConfiguradoDa503() {
        dispositivoClient
                .post()
                .uri("/ingesta/traccar")
                .header("X-Waypoint-Secreto", "lo-que-sea")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.SERVICE_UNAVAILABLE);
    }
}
