package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.reset;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.application.SenalesDeDispositivos;
import com.promethea.atlas.waypoint.telemetry.application.PublicadorDeTelemetria;
import com.promethea.atlas.waypoint.telemetry.infrastructure.rest.FlotaDePrueba.Dispositivo;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;

/**
 * La última señal y el último rechazo que se ven en la API después de enviar por cada ruta, con
 * Postgres real.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = "waypoint.ingesta.traccar-secreto=secreto-de-las-pruebas")
@AutoConfigureWebTestClient
class ConexionDeGpsTests {

    private static final String IMEI = "490154203237518";
    private static final Duration LIMITE = Duration.ofSeconds(10);

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;
    @Autowired SenalesDeDispositivos senales;
    @MockitoBean PublicadorDeTelemetria publicador;

    private WebTestClient equipo;
    private Dispositivo dispositivo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        senales.olvidar();
        reset(publicador);
        when(publicador.publicar(any(), any())).thenReturn(Mono.empty());
        equipo = FlotaDePrueba.sinJwt(client);
        dispositivo = FlotaDePrueba.completo(client, IMEI, "ABC-010");
    }

    /** La base es compartida con las demás clases: no dejar aquí el IMEI registrado. */
    @AfterEach
    void vaciar() {
        limpiador.limpiar();
    }

    private WebTestClient.ResponseSpec celular(String token, String extra) {
        return equipo.get()
                .uri(
                        "/ingesta/osmand?id=%s&timestamp=%d&token=%s&%s"
                                .formatted(IMEI, Instant.now().getEpochSecond(), token, extra))
                .exchange();
    }

    private WebTestClient.ResponseSpec buenaDelCelular() {
        return celular(dispositivo.token(), "lat=-0.18&lon=-78.46&speed=10&accuracy=8");
    }

    private WebTestClient.ResponseSpec pasarela(double lat) {
        return equipo.post()
                .uri("/ingesta/traccar")
                .header("X-Waypoint-Secreto", "secreto-de-las-pruebas")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue(
                        """
                        {"position":{"latitude":%s,"longitude":-78.46,"speed":0},
                        "device":{"uniqueId":"%s"}}
                        """
                                .formatted(lat, IMEI))
                .exchange();
    }

    private Map<String, Object> conexion() {
        return Objects.requireNonNull(
                client.get()
                        .uri("/gps-devices/{id}/connection", dispositivo.id())
                        .exchange()
                        .expectStatus()
                        .isOk()
                        .expectHeader()
                        .valueEquals("Cache-Control", "no-store")
                        .expectBody(new ParameterizedTypeReference<Map<String, Object>>() {})
                        .returnResult()
                        .getResponseBody());
    }

    private Object motivo() {
        return ((Map<?, ?>) Objects.requireNonNull(conexion().get("lastRejection"))).get("reason");
    }

    private Object fuente() {
        return ((Map<?, ?>) Objects.requireNonNull(conexion().get("lastSignal"))).get("source");
    }

    private void liberar() {
        client.delete()
                .uri("/gps-devices/{id}/vehicle", dispositivo.id())
                .exchange()
                .expectStatus()
                .isOk();
    }

    private long contar(String sql) {
        return Objects.requireNonNull(
                db.sql(sql).map(fila -> fila.get(0, Long.class)).one().block());
    }

    private void esperarGuardado(String columna) {
        await().atMost(LIMITE)
                .untilAsserted(
                        () ->
                                assertThat(
                                                contar(
                                                        "SELECT count(%s) FROM gps_device_signal"
                                                                .formatted(columna)))
                                        .isEqualTo(1));
    }

    @Test
    void sinNadaRecibidoTodoEsNulo() {
        assertThat(conexion())
                .containsOnlyKeys("lastSignal", "lastRejection", "lastReading")
                .allSatisfy((campo, valor) -> assertThat(valor).isNull());
    }

    @Test
    void unaLecturaAceptadaDelCelularSeVeEnLaConexionYEnLaLista() {
        buenaDelCelular().expectStatus().isOk();

        assertThat(fuente()).isEqualTo("CELULAR");
        assertThat(conexion().get("lastRejection")).isNull();
        client.get()
                .uri("/gps-devices/{id}/connection", dispositivo.id())
                .exchange()
                .expectBody()
                .jsonPath("$.lastReading.lat")
                .isEqualTo(-0.18)
                .jsonPath("$.lastReading.lon")
                .isEqualTo(-78.46)
                .jsonPath("$.lastReading.speedKmh")
                .isEqualTo(18.52)
                .jsonPath("$.lastReading.accuracyM")
                .isEqualTo(8.0)
                .jsonPath("$.lastReading.deviceTime")
                .exists();
        client.get()
                .uri("/gps-devices")
                .exchange()
                .expectBody()
                .jsonPath("$.items[0].lastSignal.source")
                .isEqualTo("CELULAR")
                .jsonPath("$.items[0].lastSignal.receivedAt")
                .exists()
                .jsonPath("$.items[0].lastRejection")
                .isEmpty();
    }

    @Test
    void unaLecturaDeLaPasarelaSeMarcaComoTraccar() {
        pasarela(-0.18).expectStatus().isOk();

        assertThat(fuente()).isEqualTo("TRACCAR");
    }

    @Test
    void unTokenFalsoQuedaComoRechazoYNoBorraLaUltimaSenal() {
        buenaDelCelular().expectStatus().isOk();
        Object antes = conexion().get("lastSignal");

        celular("token-falso", "lat=1&lon=2").expectStatus().isUnauthorized();

        assertThat(motivo()).isEqualTo("TOKEN_INVALIDO");
        assertThat(conexion().get("lastSignal")).isEqualTo(antes);
    }

    @Test
    void sinVehiculoQuedaRegistradoPorLasDosRutas() {
        liberar();

        buenaDelCelular().expectStatus().isEqualTo(409);
        assertThat(motivo()).isEqualTo("SIN_VEHICULO");

        senales.olvidar();
        pasarela(-0.18).expectStatus().isOk();
        assertThat(motivo()).isEqualTo("SIN_VEHICULO");
        assertThat(conexion().get("lastSignal")).isNull();
    }

    @Test
    void unaLecturaInvalidaQuedaRegistradaPorLasDosRutas() {
        celular(dispositivo.token(), "lat=95&lon=2").expectStatus().isOk();
        assertThat(motivo()).isEqualTo("LECTURA_INVALIDA");

        senales.olvidar();
        celular(dispositivo.token(), "lon=2").expectStatus().isOk();
        assertThat(motivo()).isEqualTo("LECTURA_INVALIDA");

        senales.olvidar();
        pasarela(95).expectStatus().isOk();
        assertThat(motivo()).isEqualTo("LECTURA_INVALIDA");
    }

    @Test
    void unDispositivoDeBajaQuedaRegistradoPorLasDosRutas() {
        FlotaDePrueba.darDeBaja(client, dispositivo.id());

        buenaDelCelular().expectStatus().isNotFound();
        assertThat(motivo()).isEqualTo("DISPOSITIVO_DE_BAJA");

        senales.olvidar();
        pasarela(-0.18).expectStatus().isOk();
        assertThat(motivo()).isEqualTo("DISPOSITIVO_DE_BAJA");
    }

    @Test
    void loGuardadoSobreviveAUnReinicioSinTocarElDispositivoNiLaAuditoria() {
        Object actualizado = marcaDelDispositivo();
        buenaDelCelular().expectStatus().isOk();
        esperarGuardado("signal_at");
        celular("token-falso", "lat=1&lon=2").expectStatus().isUnauthorized();
        esperarGuardado("rejection_at");
        Map<String, Object> antes = conexion();

        senales.olvidar();

        assertThat(conexion()).isEqualTo(antes);
        assertThat(marcaDelDispositivo()).isEqualTo(actualizado);
        // Solo la ingesta: la auditoría del alta del dispositivo puede llegar tarde.
        assertThat(contar("SELECT count(*) FROM audit_log WHERE path LIKE '/ingesta%'")).isZero();
    }

    private Object marcaDelDispositivo() {
        return Objects.requireNonNull(
                db.sql("SELECT updated_at, updated_by FROM gps_device WHERE imei = :imei")
                        .bind("imei", IMEI)
                        .map(fila -> fila.get(0) + " " + fila.get(1))
                        .one()
                        .block());
    }

    @Test
    void siElAlmacenDeSenalesFallaLaPosicionSeAceptaIgual() {
        ejecutar("ALTER TABLE gps_device_signal RENAME TO gps_device_signal_rota");
        try {
            buenaDelCelular().expectStatus().isOk();
            pasarela(-0.18).expectStatus().isOk();

            verify(publicador, org.mockito.Mockito.times(2)).publicar(any(), any());
            assertThat(fuente()).isEqualTo("TRACCAR");
        } finally {
            ejecutar("ALTER TABLE gps_device_signal_rota RENAME TO gps_device_signal");
        }
    }

    private void ejecutar(String sql) {
        db.sql(sql).fetch().rowsUpdated().block();
    }

    @Test
    void laConexionDeUnDispositivoQueNoExisteDa404() {
        client.get()
                .uri("/gps-devices/{id}/connection", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }
}
