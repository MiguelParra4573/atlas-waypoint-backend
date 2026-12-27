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
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/** Cada código de respuesta de {@code POST /ingesta/traccar}, con el secreto configurado. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "waypoint.ingesta.traccar-secreto=secreto-de-las-pruebas")
@AutoConfigureWebTestClient
@ExtendWith(OutputCaptureExtension.class)
class IngestaTraccarControllerTests {

    private static final String IMEI = "490154203237518";
    private static final String SECRETO = "secreto-de-las-pruebas";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @MockitoBean PublicadorDeTelemetria publicador;

    private WebTestClient servidorTraccar;
    private Dispositivo dispositivo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        reset(publicador);
        when(publicador.publicar(any(), any())).thenReturn(Mono.empty());
        servidorTraccar = FlotaDePrueba.sinJwt(client);
        dispositivo = FlotaDePrueba.completo(client, IMEI, "ABC-002");
    }

    private static String reenvio(String imei, String fixTime, double lat, double precision) {
        return """
        {"position":{"id":1,"deviceId":3,"fixTime":"%s","latitude":%s,"longitude":-77.04,
        "speed":10.0,"course":180,"accuracy":%s,"attributes":{}},
        "device":{"id":3,"name":"Camión","uniqueId":"%s"}}
        """
                .formatted(fixTime, lat, precision, imei);
    }

    private WebTestClient.ResponseSpec enviar(String secreto, String cuerpo) {
        return servidorTraccar
                .post()
                .uri("/ingesta/traccar")
                .headers(
                        h -> {
                            if (secreto != null) {
                                h.set("X-Waypoint-Secreto", secreto);
                            }
                        })
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(cuerpo)
                .exchange();
    }

    @Test
    void conElSecretoAceptaYPublicaSinTokenDeDispositivo() {
        enviar(SECRETO, reenvio(IMEI, Instant.now().toString(), -12.05, 5))
                .expectStatus()
                .isOk()
                .expectBody()
                .isEmpty();

        ArgumentCaptor<LecturaDeDispositivo> lectura =
                ArgumentCaptor.forClass(LecturaDeDispositivo.class);
        verify(publicador).publicar(eq(dispositivo.vehicleId()), lectura.capture());
        assertThat(lectura.getValue().speedKmh()).isEqualTo(18.52);
        assertThat(lectura.getValue().headingDeg()).isEqualTo(180);
    }

    @Test
    void sinSecretoOConUnoDistintoDa401() {
        String cuerpo = reenvio(IMEI, Instant.now().toString(), -12.05, 5);

        enviar(null, cuerpo).expectStatus().isUnauthorized();
        enviar("otro", cuerpo).expectStatus().isUnauthorized();
        verify(publicador, never()).publicar(any(), any());
    }

    @Test
    void unUniqueIdQueNoExisteSeDaPorRecibidoYSoloQuedaEnElLogEnmascarado(CapturedOutput salida) {
        enviar(SECRETO, reenvio("999999999999999", Instant.now().toString(), 1, 5))
                .expectStatus()
                .isOk();

        verify(publicador, never()).publicar(any(), any());
        assertThat(salida).contains("***********9999").doesNotContain("999999999999999");
    }

    @Test
    void unDispositivoSinVehiculoODeBajaSeDaPorRecibido() {
        String libre = "356938035643809";
        FlotaDePrueba.dispositivo(client, libre);
        enviar(SECRETO, reenvio(libre, Instant.now().toString(), 1, 5)).expectStatus().isOk();

        FlotaDePrueba.darDeBaja(client, dispositivo.id());
        enviar(SECRETO, reenvio(IMEI, Instant.now().toString(), 1, 5)).expectStatus().isOk();

        verify(publicador, never()).publicar(any(), any());
    }

    @Test
    void losDatosImposiblesSeDanPorRecibidosYNoSePublican() {
        enviar(SECRETO, reenvio(IMEI, Instant.now().toString(), 95, 5)).expectStatus().isOk();
        enviar(SECRETO, reenvio(IMEI, Instant.now().toString(), 1, 900)).expectStatus().isOk();
        enviar(SECRETO, reenvio(IMEI, Instant.now().plusSeconds(900).toString(), 1, 5))
                .expectStatus()
                .isOk();
        enviar(SECRETO, "{}").expectStatus().isOk();
        enviar(SECRETO, "no es json").expectStatus().isOk();
        verify(publicador, never()).publicar(any(), any());
    }
}
