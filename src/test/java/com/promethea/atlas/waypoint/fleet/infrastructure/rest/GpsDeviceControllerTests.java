package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;

@Import(TestcontainersConfiguration.class)
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class GpsDeviceControllerTests {

    private static final String IMEI_1 = "490154203237518";
    private static final String IMEI_2 = "356938035643809";

    @Autowired WebTestClient client;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    private GpsDeviceResponse registrar(String imei) {
        return client.post()
                .uri("/gps-devices")
                .bodyValue(new GpsDeviceRequest(imei, "GT06"))
                .exchange()
                .expectStatus()
                .isCreated()
                .expectBody(GpsDeviceResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private UUID vehiculo(String placa) {
        return client.post()
                .uri("/vehicles")
                .bodyValue(new VehicleRequest(placa, "TRUCK", 1000))
                .exchange()
                .expectBody(VehicleResponse.class)
                .returnResult()
                .getResponseBody()
                .id();
    }

    private WebTestClient.ResponseSpec asignar(UUID dispositivo, UUID vehiculo) {
        return client.put()
                .uri("/gps-devices/{id}/vehicle", dispositivo)
                .bodyValue(new GpsDeviceVehicleRequest(vehiculo))
                .exchange();
    }

    @Test
    void registrarDejaElDispositivoLibreYActivo() {
        GpsDeviceResponse d = registrar("490154-203237 518");

        assertThat(d.imei()).isEqualTo(IMEI_1);
        assertThat(d.active()).isTrue();
        assertThat(d.vehicleId()).isNull();
    }

    @Test
    void imeiConLuhnInvalidoDa422ConElCampo() {
        client.post()
                .uri("/gps-devices")
                .bodyValue(new GpsDeviceRequest("490154203237519", "GT06"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("imei");
    }

    @Test
    void imeiRepetidoDa409AunqueEsteDeBaja() {
        GpsDeviceResponse d = registrar(IMEI_1);
        client.patch()
                .uri("/gps-devices/{id}", d.id())
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();

        client.post()
                .uri("/gps-devices")
                .bodyValue(new GpsDeviceRequest(IMEI_1, "GT06"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void editarCambiaElModeloYElImeiNoPuedeSerElDeOtro() {
        GpsDeviceResponse a = registrar(IMEI_1);
        registrar(IMEI_2);

        client.put()
                .uri("/gps-devices/{id}", a.id())
                .bodyValue(new GpsDeviceRequest(IMEI_1, "FMB920"))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.model")
                .isEqualTo("FMB920");
        client.put()
                .uri("/gps-devices/{id}", a.id())
                .bodyValue(new GpsDeviceRequest(IMEI_2, "FMB920"))
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
        client.put()
                .uri("/gps-devices/{id}", UUID.randomUUID())
                .bodyValue(new GpsDeviceRequest(IMEI_1, "x"))
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void asignarLiberarYReasignarFunciona() {
        UUID v1 = vehiculo("ABC-123");
        UUID v2 = vehiculo("ABC-124");
        GpsDeviceResponse d = registrar(IMEI_1);

        asignar(d.id(), v1)
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.vehicleId")
                .isEqualTo(v1.toString());
        asignar(d.id(), v1).expectStatus().isOk();
        asignar(d.id(), v2).expectStatus().isEqualTo(HttpStatus.CONFLICT);

        client.delete()
                .uri("/gps-devices/{id}/vehicle", d.id())
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.vehicleId")
                .doesNotExist();
        asignar(d.id(), v2).expectStatus().isOk();
    }

    @Test
    void unVehiculoNoAdmiteUnSegundoDispositivoActivo() {
        UUID v = vehiculo("ABC-123");
        GpsDeviceResponse a = registrar(IMEI_1);
        GpsDeviceResponse b = registrar(IMEI_2);
        asignar(a.id(), v).expectStatus().isOk();

        asignar(b.id(), v).expectStatus().isEqualTo(HttpStatus.CONFLICT);

        client.patch()
                .uri("/gps-devices/{id}", a.id())
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();
        asignar(b.id(), v).expectStatus().isOk();
    }

    @Test
    void darDeBajaLiberaYUnoDeBajaNoSeAsigna() {
        UUID v = vehiculo("ABC-123");
        GpsDeviceResponse d = registrar(IMEI_1);
        asignar(d.id(), v).expectStatus().isOk();

        client.patch()
                .uri("/gps-devices/{id}", d.id())
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .jsonPath("$.vehicleId")
                .doesNotExist();
        asignar(d.id(), v).expectStatus().isEqualTo(HttpStatus.CONFLICT);
    }

    @Test
    void asignarAVehiculoInexistenteEs404() {
        GpsDeviceResponse d = registrar(IMEI_1);

        asignar(d.id(), UUID.randomUUID()).expectStatus().isNotFound();
    }

    @Test
    void retirarElVehiculoLiberaSuDispositivoYNoAdmiteAsignacion() {
        UUID v = vehiculo("ABC-123");
        GpsDeviceResponse d = registrar(IMEI_1);
        asignar(d.id(), v).expectStatus().isOk();

        client.post().uri("/vehicles/{id}/decommission", v).exchange().expectStatus().isOk();

        client.get()
                .uri("/gps-devices?vehicleId={v}", v)
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(0);
        asignar(d.id(), v).expectStatus().isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
    }

    @Test
    void listarFiltraPorVehiculoYPorActivo() {
        UUID v = vehiculo("ABC-123");
        GpsDeviceResponse a = registrar(IMEI_1);
        GpsDeviceResponse b = registrar(IMEI_2);
        asignar(a.id(), v).expectStatus().isOk();
        client.patch()
                .uri("/gps-devices/{id}", b.id())
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();

        client.get()
                .uri("/gps-devices?vehicleId={v}", v)
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(1)
                .jsonPath("$.items[0].id")
                .isEqualTo(a.id().toString());
        client.get().uri("/gps-devices").exchange().expectBody().jsonPath("$.total").isEqualTo(1);
        client.get()
                .uri("/gps-devices?active=false")
                .exchange()
                .expectBody()
                .jsonPath("$.items[0].id")
                .isEqualTo(b.id().toString());
        client.get()
                .uri("/gps-devices?active=all")
                .exchange()
                .expectBody()
                .jsonPath("$.total")
                .isEqualTo(2);
    }

    @Test
    void generarTokenLoDevuelveUnaVezYMarcaTieneToken() {
        UUID id = registrar(IMEI_1).id();
        assertThat(registrar(IMEI_2).tieneToken()).isFalse();

        TokenDeDispositivoResponse primero = generarToken(id);

        assertThat(primero.token()).matches("[A-Za-z0-9_-]{43}");
        client.get()
                .uri("/gps-devices")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(String.class)
                .value(
                        cuerpo -> {
                            assertThat(cuerpo).contains("\"tieneToken\":true");
                            assertThat(cuerpo).doesNotContain(primero.token());
                        });
    }

    @Test
    void regenerarElTokenDaUnoDistinto() {
        UUID id = registrar(IMEI_1).id();

        assertThat(generarToken(id).token()).isNotEqualTo(generarToken(id).token());
    }

    @Test
    void generarTokenDeUnoInexistenteEs404() {
        client.post()
                .uri("/gps-devices/{id}/token", UUID.randomUUID())
                .exchange()
                .expectStatus()
                .isNotFound();
    }

    @Test
    void generarTokenDeUnoDeBajaEs409() {
        UUID id = registrar(IMEI_1).id();
        client.patch()
                .uri("/gps-devices/{id}", id)
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();

        client.post()
                .uri("/gps-devices/{id}/token", id)
                .exchange()
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT);
    }

    private TokenDeDispositivoResponse generarToken(UUID id) {
        return client.post()
                .uri("/gps-devices/{id}/token", id)
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(TokenDeDispositivoResponse.class)
                .returnResult()
                .getResponseBody();
    }
}
