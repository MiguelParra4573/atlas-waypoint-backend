package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.infrastructure.rest.ActivoRequest;
import com.promethea.atlas.waypoint.fleet.infrastructure.rest.GpsDeviceRequest;
import com.promethea.atlas.waypoint.fleet.infrastructure.rest.GpsDeviceResponse;
import com.promethea.atlas.waypoint.fleet.infrastructure.rest.GpsDeviceVehicleRequest;
import com.promethea.atlas.waypoint.fleet.infrastructure.rest.TokenDeDispositivoResponse;
import com.promethea.atlas.waypoint.fleet.infrastructure.rest.VehicleRequest;
import com.promethea.atlas.waypoint.fleet.infrastructure.rest.VehicleResponse;
import java.util.Objects;
import java.util.UUID;
import org.springframework.http.HttpHeaders;
import org.springframework.test.web.reactive.server.WebTestClient;

/**
 * Monta por la API de administración lo que la ingesta HTTP necesita: un vehículo, un dispositivo
 * asignado y su token. {@code admin} es el cliente con el JWT de pruebas; {@link #sinJwt} devuelve
 * el de un dispositivo, que no lleva ninguna credencial salvo la suya.
 */
final class FlotaDePrueba {

    record Dispositivo(UUID id, String imei, UUID vehicleId, String token) {}

    private FlotaDePrueba() {}

    static WebTestClient sinJwt(WebTestClient admin) {
        return admin.mutate()
                .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                .build();
    }

    static UUID vehiculo(WebTestClient admin, String placa) {
        return Objects.requireNonNull(
                        admin.post()
                                .uri("/vehicles")
                                .bodyValue(new VehicleRequest(placa, "TRUCK", 1000))
                                .exchange()
                                .expectStatus()
                                .isCreated()
                                .expectBody(VehicleResponse.class)
                                .returnResult()
                                .getResponseBody())
                .id();
    }

    static UUID dispositivo(WebTestClient admin, String imei) {
        return Objects.requireNonNull(
                        admin.post()
                                .uri("/gps-devices")
                                .bodyValue(new GpsDeviceRequest(imei, "Traccar Client"))
                                .exchange()
                                .expectStatus()
                                .isCreated()
                                .expectBody(GpsDeviceResponse.class)
                                .returnResult()
                                .getResponseBody())
                .id();
    }

    static String token(WebTestClient admin, UUID dispositivo) {
        return Objects.requireNonNull(
                        admin.post()
                                .uri("/gps-devices/{id}/token", dispositivo)
                                .exchange()
                                .expectStatus()
                                .isOk()
                                .expectBody(TokenDeDispositivoResponse.class)
                                .returnResult()
                                .getResponseBody())
                .token();
    }

    /** Dispositivo activo, con vehículo asignado y token generado. */
    static Dispositivo completo(WebTestClient admin, String imei, String placa) {
        UUID vehiculo = vehiculo(admin, placa);
        UUID dispositivo = dispositivo(admin, imei);
        admin.put()
                .uri("/gps-devices/{id}/vehicle", dispositivo)
                .bodyValue(new GpsDeviceVehicleRequest(vehiculo))
                .exchange()
                .expectStatus()
                .isOk();
        return new Dispositivo(dispositivo, imei, vehiculo, token(admin, dispositivo));
    }

    static void darDeBaja(WebTestClient admin, UUID dispositivo) {
        admin.patch()
                .uri("/gps-devices/{id}", dispositivo)
                .bodyValue(new ActivoRequest(false))
                .exchange()
                .expectStatus()
                .isOk();
    }
}
