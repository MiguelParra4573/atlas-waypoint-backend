package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.function.Supplier;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import reactor.core.publisher.Mono;
import reactor.core.scheduler.Schedulers;

/** Confirmar, reabrir, cancelar y cambiar de vehículo (P23, etapas 6 y 7). */
class CicloDeJornadaTests extends JornadasPorApi {

    private WebTestClient.ResponseSpec pasar(UUID id, String accion, int version) {
        return client.post()
                .uri("/workdays/{id}/" + accion, id)
                .bodyValue(Map.of("version", version))
                .exchange();
    }

    private WebTestClient.ResponseSpec cambiarVehiculo(UUID id, int version, UUID vehiculo) {
        return client.put()
                .uri("/workdays/{id}/vehicle", id)
                .bodyValue(Map.of("version", version, "vehicleId", vehiculo))
                .exchange();
    }

    private UUID placa(String placa) {
        return uno("SELECT id FROM vehicle WHERE plate = '" + placa + "'");
    }

    private long asignados(UUID vehiculo) {
        return contar("delivery WHERE vehicle_id = '" + vehiculo + "'");
    }

    private Map<String, Object> pesado(String codigo, double lat, int kilos) {
        var fila = fila(codigo, lat);
        fila.put("cargoKg", kilos);
        return fila;
    }

    private static int estado(WebTestClient.ResponseSpec respuesta) {
        return respuesta.expectBody(String.class).returnResult().getStatus().value();
    }

    private static List<Integer> aLaVez(
            Supplier<WebTestClient.ResponseSpec> una, Supplier<WebTestClient.ResponseSpec> otra) {
        return Stream.of(una, otra)
                .map(p -> CompletableFuture.supplyAsync(() -> estado(p.get())))
                .toList()
                .stream()
                .map(CompletableFuture::join)
                .toList();
    }

    @Test
    void confirmarAsignaLosPaquetesAlVehiculo() {
        WorkdayResponse borrador =
                guardar(
                                fila("A", -0.2),
                                fila("B", -0.3),
                                fila("OTRA", "PBB-1234", dias.get(0), -0.2))
                        .get(0);

        WorkdayResponse confirmada = jornada(pasar(borrador.id(), "confirm", 0));

        assertThat(confirmada.status()).isEqualTo("CONFIRMED");
        assertThat(confirmada.version()).isEqualTo(1);
        assertThat(codigos(confirmada)).containsExactly("A", "B");
        assertThat(confirmada.route()).isEqualTo(borrador.route());
        assertThat(confirmada.issues()).isEmpty();
        assertThat(asignados(placa("PBA-1234"))).isEqualTo(2);
        assertThat(contar("delivery WHERE status = 'PENDING'")).isEqualTo(3);
        assertThat(contar("vehicle WHERE status = 'IDLE'")).as("todavía no salió").isEqualTo(2);
        // Igual que al asignar una entrega suelta: el evento sale cuando cambia su estado.
        assertThat(contar("outbox")).isZero();
    }

    /** Criterio 5 de P23. */
    @Test
    void conDosPaquetesDe600KgEnUnVehiculoDe1000SobranDoscientos() {
        WorkdayResponse borrador = guardar(pesado("A", -0.2, 600), pesado("B", -0.3, 600)).get(0);
        assertThat(borrador.issues()).containsExactly("OVER_CAPACITY");

        conflicto(
                pasar(borrador.id(), "confirm", 0),
                "La carga supera en 200 kg la capacidad del vehículo. Quita paquetes o elige otro"
                        + " vehículo.");
        assertThat(leer(borrador.id())).isEqualTo(borrador);

        ejecutar("UPDATE vehicle SET capacity_kg = 1200");
        jornada(pasar(borrador.id(), "confirm", 0));
    }

    @Test
    void sinCapacidadDeclaradaNoHayLimite() {
        UUID id = guardar(pesado("A", -0.2, 90_000)).get(0).id();
        ejecutar("UPDATE vehicle SET capacity_kg = NULL");

        assertThat(jornada(pasar(id, "confirm", 0)).status()).isEqualTo("CONFIRMED");
    }

    @Test
    void sinTrazoNoSeConfirma() {
        motor.caido = true;
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        conflicto(
                pasar(id, "confirm", 0),
                "Falta el recorrido por las calles. Vuelve a calcularlo antes de confirmar la"
                        + " ruta.");

        motor.caido = false;
        jornada(reintentar(id, 0));
        jornada(pasar(id, "confirm", 1));
    }

    @Test
    void conElVehiculoFueraDeServicioOLaFechaPasadaNoSeConfirma() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        ejecutar("UPDATE vehicle SET status = 'MAINTENANCE'");
        conflicto(
                pasar(id, "confirm", 0),
                "El vehículo no está operativo. Elige otro antes de confirmar la ruta.");

        ejecutar("UPDATE vehicle SET status = 'IDLE'");
        LocalDate ayer = LocalDate.now(DeliveryWindowTemplate.ZONA).minusDays(1);
        ejecutar("UPDATE workday SET work_date = '" + ayer + "'");
        conflicto(pasar(id, "confirm", 0), "La fecha de la ruta ya pasó: no se puede confirmar.");

        assertThat(contar("delivery WHERE vehicle_id IS NOT NULL")).isZero();
        assertThat(leer(id).version()).isZero();
    }

    @Test
    void sinPaquetesNoSeConfirma() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        ejecutar("DELETE FROM delivery");

        conflicto(
                pasar(id, "confirm", 0),
                "La ruta no tiene paquetes. Agrega al menos uno antes de confirmarla.");
    }

    @Test
    void pasarseDeLaHoraNoImpideConfirmar() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        ejecutar("UPDATE workday SET return_limit_at = departure_at + interval '1 minute'");

        assertThat(jornada(pasar(id, "confirm", 0)).issues()).containsExactly("OVERTIME");
    }

    @Test
    void reabrirQuitaElVehiculoALosPaquetesYSePuedeEditarYConfirmarOtraVez() {
        UUID id = guardar(fila("A", -0.2), fila("B", -0.3)).get(0).id();
        jornada(pasar(id, "confirm", 0));

        WorkdayResponse abierta = jornada(pasar(id, "reopen", 1));

        assertThat(abierta.status()).isEqualTo("DRAFT");
        assertThat(abierta.version()).isEqualTo(2);
        assertThat(codigos(abierta)).containsExactly("A", "B");
        assertThat(contar("delivery WHERE vehicle_id IS NOT NULL")).isZero();

        UUID b = abierta.stops().get(1).packages().get(0).deliveryId();
        jornada(client.delete().uri("/workdays/{id}/packages/{b}?version=2", id, b).exchange());
        assertThat(codigos(jornada(pasar(id, "confirm", 3)))).containsExactly("A");
        assertThat(asignados(placa("PBA-1234"))).isEqualTo(1);
    }

    @Test
    void cancelarLiberaLosPaquetesYElDiaDelVehiculo() {
        UUID id = guardar(fila("A", -0.2), fila("B", -0.3)).get(0).id();
        jornada(pasar(id, "confirm", 0));

        WorkdayResponse cancelada = jornada(pasar(id, "cancel", 1));

        assertThat(cancelada.status()).isEqualTo("CANCELLED");
        assertThat(cancelada.issues()).isEmpty();
        assertThat(cancelada.stops()).hasSize(2).allMatch(p -> p.packages().isEmpty());
        assertThat(
                        contar(
                                "delivery WHERE workday_id IS NULL AND workday_stop_id IS NULL"
                                        + " AND vehicle_id IS NULL AND status = 'PENDING'"
                                        + " AND package_code IN ('A', 'B') AND attempt = 1"))
                .isEqualTo(2);

        WorkdayResponse otra = guardar(fila("C", -0.2)).get(0);
        assertThat(otra.id()).isNotEqualTo(id);
        assertThat(otra.vehicle().plate()).isEqualTo("PBA-1234");
    }

    @Test
    void laListaDeUnaRutaCanceladaSePuedeVolverACargar() {
        UUID id = guardar(fila("A", -0.2), fila("B", -0.3)).get(0).id();
        jornada(pasar(id, "confirm", 0));
        jornada(pasar(id, "cancel", 1));

        WorkdayResponse otra = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);

        assertThat(otra.id()).isNotEqualTo(id);
        assertThat(codigos(otra)).containsExactlyInAnyOrder("A", "B");
        assertThat(contar("delivery WHERE package_code IN ('A', 'B')")).isEqualTo(2);
    }

    @Test
    void unBorradorTambienSeCancela() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        assertThat(jornada(pasar(id, "cancel", 0)).status()).isEqualTo("CANCELLED");
        assertThat(contar("delivery WHERE workday_id IS NULL")).isEqualTo(1);
    }

    /** Un paquete libre tampoco es una entrega suelta. */
    @Test
    void losPaquetesNoSeMuevenPorLasRutasDeEntregas() {
        UUID otro = placa("PBB-1234");
        WorkdayResponse confirmada = guardar(fila("A", -0.2)).get(0);
        UUID paquete = confirmada.stops().get(0).packages().get(0).deliveryId();
        jornada(pasar(confirmada.id(), "confirm", 0));

        for (int version : new int[] {1, 2}) {
            client.put()
                    .uri("/deliveries/{id}/vehicle", paquete)
                    .bodyValue(Map.of("vehicleId", otro))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.CONFLICT);
            client.post()
                    .uri("/deliveries/{id}/fail", paquete)
                    .bodyValue(Map.of("reason", "NO_TIME"))
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.CONFLICT);
            client.post()
                    .uri("/deliveries/{id}/confirm", paquete)
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.CONFLICT);
            client.get()
                    .uri("/deliveries")
                    .exchange()
                    .expectBody()
                    .jsonPath("$.total")
                    .isEqualTo(0);
            if (version == 1) {
                jornada(pasar(confirmada.id(), "cancel", version));
            }
        }
        assertThat(contar("delivery WHERE status = 'PENDING' AND vehicle_id IS NULL")).isEqualTo(1);
    }

    @Test
    void repetirUnaTransicionDa409YNoCambiaNada() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        conflicto(pasar(id, "reopen", 0), "La ruta ya está en borrador.");

        WorkdayResponse confirmada = jornada(pasar(id, "confirm", 0));
        conflicto(pasar(id, "confirm", 0), CAMBIO);
        conflicto(pasar(id, "confirm", 1), "La ruta ya está confirmada.");
        assertThat(leer(id)).isEqualTo(confirmada);

        WorkdayResponse cancelada = jornada(pasar(id, "cancel", 1));
        conflicto(pasar(id, "cancel", 1), CAMBIO);
        conflicto(pasar(id, "cancel", 2), "La ruta ya está cancelada.");
        conflicto(pasar(id, "reopen", 2), "La ruta está cancelada: no se puede reabrir.");
        assertThat(leer(id)).isEqualTo(cancelada);
        assertThat(contar("outbox")).isZero();
    }

    @Test
    void unaQueYaSalioNoSeReabreNiSeCancelaNiCambiaDeVehiculo() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        jornada(pasar(id, "confirm", 0));
        ejecutar("UPDATE workday SET status = 'IN_PROGRESS', departed_at = now()");

        conflicto(pasar(id, "reopen", 1), "La ruta está en curso: no se puede reabrir.");
        conflicto(pasar(id, "cancel", 1), "La ruta está en curso: no se puede cancelar.");
        conflicto(
                cambiarVehiculo(id, 1, placa("PBB-1234")),
                "La ruta está en curso: ya no se puede cambiar su vehículo.");
        assertThat(asignados(placa("PBA-1234"))).isEqualTo(1);
    }

    @Test
    void laQueNoExisteDa404YSinVersionDa422() {
        UUID nadie = UUID.randomUUID();
        for (String accion : List.of("confirm", "reopen", "cancel")) {
            pasar(nadie, accion, 0).expectStatus().isNotFound();
            client.post()
                    .uri("/workdays/{id}/" + accion, nadie)
                    .bodyValue(Map.of())
                    .exchange()
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT);
        }
        cambiarVehiculo(nadie, 0, placa("PBB-1234")).expectStatus().isNotFound();
    }

    @Test
    void dosConfirmacionesALaVezSoloGanaUna() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        assertThat(aLaVez(() -> pasar(id, "confirm", 0), () -> pasar(id, "confirm", 0)))
                .containsExactlyInAnyOrder(200, 409);

        assertThat(leer(id).version()).isEqualTo(1);
        assertThat(asignados(placa("PBA-1234"))).isEqualTo(1);
    }

    @Test
    void confirmarYCancelarALaVezNoDejaUnaMezcla() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        assertThat(aLaVez(() -> pasar(id, "confirm", 0), () -> pasar(id, "cancel", 0)))
                .containsExactlyInAnyOrder(200, 409);

        boolean confirmada = leer(id).status().equals("CONFIRMED");
        assertThat(contar("delivery WHERE workday_id IS NOT NULL AND vehicle_id IS NOT NULL"))
                .isEqualTo(confirmada ? 1 : 0);
        assertThat(contar("delivery WHERE workday_id IS NULL AND vehicle_id IS NULL"))
                .isEqualTo(confirmada ? 0 : 1);
    }

    /** El paquete no entra en una ruta que se confirmó mientras respondía el motor. */
    @Test
    void confirmarGanaAUnaEdicionEnMarcha() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        motor.antesDeTrazar =
                Mono.fromRunnable(() -> jornada(pasar(id, "confirm", 0)))
                        .subscribeOn(Schedulers.boundedElastic())
                        .then();

        var nuevo = fila("B", -0.3);
        nuevo.put("version", 0);
        nuevo.remove("date");
        nuevo.remove("plate");
        conflicto(
                client.post().uri("/workdays/{id}/packages", id).bodyValue(nuevo).exchange(),
                CAMBIO);

        assertThat(codigos(leer(id))).containsExactly("A");
        assertThat(contar("delivery")).isEqualTo(1);
    }

    /** La regla de la base hace fallar los paquetes cuando la jornada ya se escribió. */
    @Test
    void siFallanLosPaquetesLaJornadaTampocoCambia() {
        WorkdayResponse borrador = guardar(fila("A", -0.2)).get(0);
        ejecutar("ALTER TABLE delivery ADD CONSTRAINT falla CHECK (vehicle_id IS NULL)");
        try {
            pasar(borrador.id(), "confirm", 0).expectStatus().is5xxServerError();
        } finally {
            ejecutar("ALTER TABLE delivery DROP CONSTRAINT falla");
        }
        assertThat(leer(borrador.id())).isEqualTo(borrador);

        WorkdayResponse confirmada = jornada(pasar(borrador.id(), "confirm", 0));
        ejecutar("ALTER TABLE delivery ADD CONSTRAINT falla CHECK (vehicle_id IS NOT NULL)");
        try {
            pasar(borrador.id(), "cancel", 1).expectStatus().is5xxServerError();
            pasar(borrador.id(), "reopen", 1).expectStatus().is5xxServerError();
        } finally {
            ejecutar("ALTER TABLE delivery DROP CONSTRAINT falla");
        }
        assertThat(leer(borrador.id())).isEqualTo(confirmada);
        assertThat(asignados(placa("PBA-1234"))).isEqualTo(1);
    }

    /** Criterio 13 de P23. */
    @Test
    void siElVehiculoEntraAMantenimientoLaRutaPasaAOtroConSusPaquetes() {
        UUID id = guardar(fila("A", -0.2), fila("B", -0.3)).get(0).id();
        jornada(pasar(id, "confirm", 0));
        ejecutar("UPDATE vehicle SET status = 'MAINTENANCE' WHERE plate = 'PBA-1234'");
        assertThat(leer(id).issues()).containsExactly("VEHICLE_NOT_OPERATIONAL");

        WorkdayResponse movida = jornada(cambiarVehiculo(id, 1, placa("PBB-1234")));

        assertThat(movida.status()).isEqualTo("CONFIRMED");
        assertThat(movida.version()).isEqualTo(2);
        assertThat(movida.vehicle().plate()).isEqualTo("PBB-1234");
        assertThat(movida.issues()).isEmpty();
        assertThat(asignados(placa("PBB-1234"))).isEqualTo(2);
        assertThat(asignados(placa("PBA-1234"))).isZero();
    }

    @Test
    void enBorradorCambiaElVehiculoPeroLosPaquetesSiguenSinEl() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        WorkdayResponse movida = jornada(cambiarVehiculo(id, 0, placa("PBB-1234")));
        assertThat(movida.vehicle().plate()).isEqualTo("PBB-1234");
        assertThat(contar("delivery WHERE vehicle_id IS NOT NULL")).isZero();

        assertThat(jornada(cambiarVehiculo(id, 1, placa("PBB-1234")))).isEqualTo(movida);
        conflicto(cambiarVehiculo(id, 0, placa("PBA-1234")), CAMBIO);
    }

    @Test
    void unVehiculoQueNoSirveDa422EnVehicleId() {
        WorkdayResponse borrador = guardar(pesado("A", -0.2, 600)).get(0);
        UUID otro = placa("PBB-1234");
        ejecutar("UPDATE vehicle SET capacity_kg = 500 WHERE plate = 'PBB-1234'");
        noSirve(
                cambiarVehiculo(borrador.id(), 0, otro),
                "La carga de la ruta supera en 100 kg la capacidad de este vehículo. Elige otro.");
        ejecutar("UPDATE vehicle SET status = 'MAINTENANCE' WHERE plate = 'PBB-1234'");
        noSirve(
                cambiarVehiculo(borrador.id(), 0, otro),
                "Este vehículo no está operativo. Elige otro.");
        noSirve(
                cambiarVehiculo(borrador.id(), 0, UUID.randomUUID()),
                "Este vehículo no existe o fue eliminado. Elige otro.");
        assertThat(leer(borrador.id())).isEqualTo(borrador);
    }

    private static void noSirve(WebTestClient.ResponseSpec respuesta, String mensaje) {
        respuesta
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.field")
                .isEqualTo("vehicleId")
                .jsonPath("$.detail")
                .isEqualTo(mensaje);
    }

    @Test
    void unVehiculoConRutaEseDiaDa409() {
        List<WorkdayResponse> dos =
                guardar(fila("A", -0.2), fila("B", "PBB-1234", dias.get(0), -0.2));
        WorkdayResponse confirmada = jornada(pasar(dos.get(0).id(), "confirm", 0));

        conflicto(
                cambiarVehiculo(confirmada.id(), 1, placa("PBB-1234")),
                "El vehículo ya tiene una ruta para el " + dias.get(0) + ".");
        assertThat(leer(confirmada.id())).isEqualTo(confirmada);

        jornada(pasar(dos.get(1).id(), "cancel", 0));
        jornada(cambiarVehiculo(confirmada.id(), 1, placa("PBB-1234")));
    }

    @Test
    void dosRutasAlMismoVehiculoALaVezSoloUnaSeLoLleva() {
        List<WorkdayResponse> dos =
                guardar(fila("A", -0.2), fila("B", "PBB-1234", dias.get(0), -0.2));
        UUID libre = vehiculo("PBC-1234");

        assertThat(
                        aLaVez(
                                () -> cambiarVehiculo(dos.get(0).id(), 0, libre),
                                () -> cambiarVehiculo(dos.get(1).id(), 0, libre)))
                .containsExactlyInAnyOrder(200, 409);
        assertThat(contar("workday WHERE vehicle_id = '" + libre + "'")).isEqualTo(1);
    }

    @Test
    void cadaCambioQuedaAuditadoConSuNombreYElRechazadoNo() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        jornada(pasar(id, "confirm", 0));
        pasar(id, "confirm", 0).expectStatus().isEqualTo(HttpStatus.CONFLICT);
        jornada(cambiarVehiculo(id, 1, placa("PBB-1234")));
        jornada(pasar(id, "reopen", 2));
        jornada(pasar(id, "cancel", 3));

        for (String accion : List.of("CONFIRMAR", "CAMBIAR_VEHICULO", "REABRIR", "CANCELAR")) {
            esperarAuditoria(
                    "action = '"
                            + accion
                            + "' AND entity_type = 'workdays' AND entity_id = '"
                            + id
                            + "'",
                    1);
        }
    }

    /** Criterio 14 de P23. */
    @Test
    void elSupervisorNoCambiaLaRuta() {
        UUID id = guardar(fila("A", -0.2)).get(0).id();
        WebTestClient supervisor =
                client.mutate()
                        .defaultHeaders(
                                h -> {
                                    h.remove(HttpHeaders.AUTHORIZATION);
                                    h.setBearerAuth(
                                            tokens.con(EnumSet.of(Permission.VER_OPERACION)));
                                })
                        .build();

        for (String accion : List.of("confirm", "reopen", "cancel")) {
            supervisor
                    .post()
                    .uri("/workdays/{id}/" + accion, id)
                    .bodyValue(Map.of("version", 0))
                    .exchange()
                    .expectStatus()
                    .isForbidden();
        }
        assertThat(leer(id).version()).isZero();
    }
}
