package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.transaction.NoTransactionException;
import org.springframework.transaction.reactive.TransactionSynchronizationManager;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Cambiar a mano el orden y los paquetes de un borrador (P23, etapas 4 y 5). */
class EdicionDeJornadaTests extends JornadasPorApi {

    private WebTestClient.ResponseSpec ordenar(UUID id, int version, List<UUID> paradas) {
        return client.put()
                .uri("/workdays/{id}/order", id)
                .bodyValue(Map.of("version", version, "stopIds", paradas))
                .exchange();
    }

    private WebTestClient.ResponseSpec agregar(UUID id, int version, Map<String, Object> fila) {
        var cuerpo = new HashMap<>(fila);
        cuerpo.remove("date");
        cuerpo.remove("plate");
        cuerpo.put("version", version);
        return client.post().uri("/workdays/{id}/packages", id).bodyValue(cuerpo).exchange();
    }

    private WebTestClient.ResponseSpec quitar(UUID id, int version, UUID paquete) {
        return client.delete()
                .uri("/workdays/{id}/packages/{paquete}?version={v}", id, paquete, version)
                .exchange();
    }

    private static WorkdayResponse jornada(WebTestClient.ResponseSpec respuesta) {
        return respuesta
                .expectStatus()
                .isOk()
                .expectBody(WorkdayResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private static void conflicto(WebTestClient.ResponseSpec respuesta, String mensaje) {
        respuesta
                .expectStatus()
                .isEqualTo(HttpStatus.CONFLICT)
                .expectBody()
                .jsonPath("$.detail")
                .isEqualTo(mensaje);
    }

    private static final String CAMBIO =
            "La ruta cambió mientras tanto. Vuelve a cargarla y repite el cambio.";

    private static List<UUID> paradas(WorkdayResponse jornada) {
        return jornada.stops().stream().map(WorkdayResponse.Stop::id).toList();
    }

    private static UUID paquete(WorkdayResponse jornada, String codigo) {
        return jornada.stops().stream()
                .flatMap(parada -> parada.packages().stream())
                .filter(paquete -> paquete.code().equals(codigo))
                .map(WorkdayResponse.Parcel::deliveryId)
                .findFirst()
                .orElseThrow();
    }

    /** Criterio 6 de P23. */
    @Test
    void moverLaCAntesDeLaBCambiaLetrasTrazoKilometrosYHoras() {
        motor.aEscala = true;
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3), fila("C", -0.4)).get(0);
        List<UUID> ids = paradas(antes);

        WorkdayResponse despues =
                jornada(ordenar(antes.id(), 0, List.of(ids.get(0), ids.get(2), ids.get(1))));

        assertThat(despues.version()).isEqualTo(1);
        assertThat(codigos(despues)).containsExactly("A", "C", "B");
        assertThat(despues.stops())
                .extracting(WorkdayResponse.Stop::letter)
                .containsExactly("A", "B", "C");
        assertThat(paradas(despues)).containsExactly(ids.get(0), ids.get(2), ids.get(1));
        assertThat(despues.stops())
                .extracting(WorkdayResponse.Stop::legPolyline)
                .containsExactly("-0.1 a -0.2", "-0.2 a -0.4", "-0.4 a -0.3");
        assertThat(antes.route().distanceM()).isEqualTo(6000);
        assertThat(despues.route().distanceM()).isEqualTo(6000);
        assertThat(despues.route().returnPolyline()).isEqualTo("-0.3 a -0.1");
        assertThat(despues.stops().get(1).plannedArrivalAt())
                .isAfter(antes.stops().get(1).plannedArrivalAt());

        WorkdayResponse alReves =
                jornada(ordenar(antes.id(), 1, List.of(ids.get(1), ids.get(0), ids.get(2))));
        assertThat(alReves.route().distanceM()).isEqualTo(8000);
        assertThat(alReves.route().plannedReturnAt()).isAfter(antes.route().plannedReturnAt());
        assertThat(leer(antes.id())).isEqualTo(alReves);
    }

    @Test
    void elMismoOrdenNoGuardaNadaNiConsultaAlMotor() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        int llamadas = motor.llamadas.get();

        assertThat(jornada(ordenar(antes.id(), 0, paradas(antes)))).isEqualTo(antes);
        assertThat(motor.llamadas.get()).isEqualTo(llamadas);
    }

    @Test
    void unOrdenIncompletoRepetidoOConParadasAjenasDa422() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        UUID a = paradas(antes).get(0);
        UUID b = paradas(antes).get(1);

        for (List<UUID> orden :
                List.of(
                        List.<UUID>of(),
                        List.of(a),
                        List.of(a, a),
                        List.of(a, b, a),
                        List.of(a, UUID.randomUUID()))) {
            ordenar(antes.id(), 0, orden)
                    .expectStatus()
                    .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                    .expectBody()
                    .jsonPath("$.field")
                    .isEqualTo("stopIds");
        }
        assertThat(leer(antes.id())).isEqualTo(antes);
    }

    @Test
    void conElMotorCaidoElCambioSeGuardaSinTrazo() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        List<UUID> alReves = new ArrayList<>(paradas(antes));
        Collections.reverse(alReves);
        motor.caido = true;

        WorkdayResponse ordenada = jornada(ordenar(antes.id(), 0, alReves));
        assertThat(codigos(ordenada)).containsExactly("B", "A");
        assertThat(ordenada.issues()).containsExactly("ROUTE_MISSING");
        assertThat(ordenada.stops()).allMatch(parada -> parada.plannedArrivalAt() == null);

        WorkdayResponse ampliada = jornada(agregar(antes.id(), 1, fila("C", -0.4)));
        assertThat(codigos(ampliada)).containsExactly("B", "A", "C");
        assertThat(ampliada.route().status()).isEqualTo("MISSING");

        WorkdayResponse recortada = jornada(quitar(antes.id(), 2, paquete(ampliada, "A")));
        assertThat(codigos(recortada)).containsExactly("B", "C");
        assertThat(recortada.version()).isEqualTo(3);
    }

    @Test
    void laParadaNuevaVaAlFinalYSeTrazaSinReordenar() {
        WorkdayResponse antes = guardar(fila("B", -0.3), fila("C", -0.4)).get(0);

        WorkdayResponse despues = jornada(agregar(antes.id(), 0, fila("CERCA", -0.2)));

        assertThat(codigos(despues)).containsExactly("B", "C", "CERCA");
        assertThat(paradas(despues)).startsWith(paradas(antes).toArray(UUID[]::new));
        assertThat(despues.route().distanceM()).isEqualTo(4000);
        assertThat(despues.version()).isEqualTo(1);
        assertThat(despues.totalKg()).isEqualTo(30);
        assertThat(contar("delivery WHERE vehicle_id IS NOT NULL")).isZero();
    }

    @Test
    void enUnaParadaQueYaEstabaElTrazoSeConserva() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        int llamadas = motor.llamadas.get();

        WorkdayResponse conOtro = jornada(agregar(antes.id(), 0, fila("A2", -0.2)));
        assertThat(codigos(conOtro)).containsExactly("A", "A2", "B");
        assertThat(conOtro.route()).isEqualTo(antes.route());

        WorkdayResponse sinOtro = jornada(quitar(antes.id(), 1, paquete(conOtro, "A")));
        assertThat(codigos(sinOtro)).containsExactly("A2", "B");
        assertThat(sinOtro.route()).isEqualTo(antes.route());
        assertThat(paradas(sinOtro)).isEqualTo(paradas(antes));
        assertThat(motor.llamadas.get()).isEqualTo(llamadas);
    }

    @Test
    void elPaqueteSueltoPasaPorLasReglasDeUnaFila() {
        WorkdayResponse antes = guardar(fila("A", -0.2)).get(0);
        var malo = fila("A", -0.3);
        malo.put("recipient", " ");
        malo.put("cargoKg", "mucho");
        malo.put("windowStart", "10:00");
        malo.put("windowEnd", "09:00");

        agregar(antes.id(), 0, malo)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .isEqualTo(List.of("recipient", "cargoKg", "windowEnd", "code"))
                .jsonPath("$.errors[3].message")
                .isEqualTo("Ya hay un paquete con este código.");

        var perdido = fila("B", -0.3);
        perdido.remove("lat");
        perdido.remove("lon");
        agregar(antes.id(), 0, perdido)
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[*].field")
                .isEqualTo(List.of("address"));
        assertThat(leer(antes.id())).isEqualTo(antes);
    }

    @Test
    void unPaqueteNoEntregadoSeReprogramaEnVezDeCargarlo() {
        guardar(fila("P", "PBB-1234", dias.get(0), -0.2));
        ejecutar(
                "UPDATE delivery SET status = 'NOT_DELIVERED', failure_reason = 'NO_TIME'"
                        + " WHERE package_code = 'P'");
        UUID id = guardar(fila("A", -0.2)).get(0).id();

        agregar(id, 0, fila("P", -0.2))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].message")
                .isEqualTo("Este paquete no se entregó: reprográmalo en vez de cargarlo de nuevo.");
    }

    @Test
    void conCincuentaParadasNoCabeUnaMasPeroSiOtroPaquete() {
        UUID id =
                guardar(
                                IntStream.range(0, 50)
                                        .mapToObj(i -> fila("P" + i, -0.2 - i / 1000.0))
                                        .toArray())
                        .get(0)
                        .id();

        agregar(id, 0, fila("NUEVA", -0.4))
                .expectStatus()
                .isEqualTo(HttpStatus.UNPROCESSABLE_CONTENT)
                .expectBody()
                .jsonPath("$.errors[0].field")
                .isEqualTo("address");
        assertThat(jornada(agregar(id, 0, fila("OTRO", -0.2))).stops()).hasSize(50);
    }

    @Test
    void quitarElUltimoDeUnaParadaLaEliminaYSuCodigoSePuedeVolverACargar() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3), fila("C", -0.4)).get(0);

        WorkdayResponse despues = jornada(quitar(antes.id(), 0, paquete(antes, "B")));

        assertThat(codigos(despues)).containsExactly("A", "C");
        assertThat(despues.stops())
                .extracting(WorkdayResponse.Stop::letter)
                .containsExactly("A", "B");
        assertThat(despues.route().distanceM()).isEqualTo(3000);
        assertThat(
                        db.sql("SELECT position FROM workday_stop ORDER BY position")
                                .mapValue(Integer.class)
                                .all()
                                .collectList()
                                .block())
                .containsExactly(1, 2);
        assertThat(contar("delivery")).isEqualTo(2);
        assertThat(contar("location")).as("el centro y dos paradas").isEqualTo(3);

        assertThat(codigos(jornada(agregar(antes.id(), 1, fila("B", -0.3)))))
                .containsExactly("A", "C", "B");
    }

    @Test
    void elUnicoPaqueteNoSeQuita() {
        WorkdayResponse antes = guardar(fila("A", -0.2)).get(0);

        conflicto(
                quitar(antes.id(), 0, paquete(antes, "A")),
                "Es el único paquete de la ruta. Si ya no va a salir, cancela la ruta.");
        assertThat(leer(antes.id())).isEqualTo(antes);
    }

    @Test
    void unPaqueteDeOtraRutaNoSeQuitaDesdeEsta() {
        List<WorkdayResponse> dos =
                guardar(fila("A", -0.2), fila("B", "PBB-1234", dias.get(0), -0.2));

        quitar(dos.get(0).id(), 0, paquete(dos.get(1), "B")).expectStatus().isNotFound();
        assertThat(contar("delivery")).isEqualTo(2);
    }

    @Test
    void soloSeEditaUnBorradorQueExisteYConSuVersion() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        UUID a = paquete(antes, "A");
        UUID nadie = UUID.randomUUID();

        ordenar(nadie, 0, paradas(antes)).expectStatus().isNotFound();
        agregar(nadie, 0, fila("C", -0.2)).expectStatus().isNotFound();
        quitar(nadie, 0, a).expectStatus().isNotFound();
        conflicto(ordenar(antes.id(), 7, paradas(antes)), CAMBIO);
        conflicto(agregar(antes.id(), 7, fila("C", -0.2)), CAMBIO);
        conflicto(quitar(antes.id(), 7, a), CAMBIO);
        client.delete()
                .uri("/workdays/{id}/packages/{a}", antes.id(), a)
                .exchange()
                .expectStatus()
                .isBadRequest();

        ejecutar("UPDATE workday SET status = 'CONFIRMED'");
        String cerrada = "La ruta ya no está en borrador: no se pueden cambiar sus paradas.";
        conflicto(ordenar(antes.id(), 0, paradas(antes)), cerrada);
        conflicto(agregar(antes.id(), 0, fila("C", -0.2)), cerrada);
        conflicto(quitar(antes.id(), 0, a), cerrada);
        assertThat(contar("delivery")).isEqualTo(2);
    }

    @Test
    void elMotorSeConsultaFueraDeLaTransaccion() {
        WorkdayResponse antes = guardar(fila("A", -0.2)).get(0);
        var dentro = new AtomicBoolean(true);
        motor.antesDeTrazar =
                TransactionSynchronizationManager.forCurrentTransaction()
                        .map(TransactionSynchronizationManager::isActualTransactionActive)
                        .onErrorReturn(NoTransactionException.class, false)
                        .doOnNext(dentro::set)
                        .then();

        jornada(agregar(antes.id(), 0, fila("B", -0.3)));

        assertThat(dentro).isFalse();
    }

    @Test
    void elCambioQueEntraMientrasRespondeElMotorGana() {
        WorkdayResponse antes = guardar(fila("A", -0.2)).get(0);
        motor.antesDeTrazar =
                db.sql("UPDATE workday SET version = version + 1").fetch().rowsUpdated().then();

        conflicto(agregar(antes.id(), 0, fila("B", -0.3)), CAMBIO);

        assertThat(codigos(leer(antes.id()))).containsExactly("A");
    }

    @Test
    void dosCambiosALaVezSoloGanaUno() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        var llegadas = new AtomicInteger();
        motor.antesDeTrazar =
                Mono.defer(
                        () -> {
                            llegadas.incrementAndGet();
                            return Flux.interval(Duration.ofMillis(10))
                                    .filter(i -> llegadas.get() >= 2)
                                    .next()
                                    .timeout(Duration.ofSeconds(10))
                                    .then();
                        });

        List<Integer> estados =
                Stream.<Supplier<WebTestClient.ResponseSpec>>of(
                                () -> agregar(antes.id(), 0, fila("C", -0.4)),
                                () -> quitar(antes.id(), 0, paquete(antes, "A")))
                        .map(
                                cambio ->
                                        CompletableFuture.supplyAsync(
                                                () ->
                                                        cambio.get()
                                                                .expectBody(String.class)
                                                                .returnResult()
                                                                .getStatus()
                                                                .value()))
                        .toList()
                        .stream()
                        .map(CompletableFuture::join)
                        .toList();

        assertThat(estados).containsExactlyInAnyOrder(200, 409);
        WorkdayResponse despues = leer(antes.id());
        assertThat(despues.version()).isEqualTo(1);
        assertThat(codigos(despues)).isIn(List.of("A", "B", "C"), List.of("B"));
    }

    /** Otro usa el código justo antes de guardar: la parada nueva ya insertada tampoco queda. */
    @Test
    void siFallaAMitadNoQuedaNada() {
        WorkdayResponse antes = guardar(fila("A", -0.2)).get(0);
        guardar(fila("X", "PBB-1234", dias.get(0), -0.2));
        motor.antesDeTrazar =
                db.sql("UPDATE delivery SET package_code = 'B' WHERE package_code = 'X'")
                        .fetch()
                        .rowsUpdated()
                        .then();

        conflicto(agregar(antes.id(), 0, fila("B", -0.3)), "Ya hay un paquete con el código B.");

        assertThat(leer(antes.id())).isEqualTo(antes);
        assertThat(contar("workday_stop")).isEqualTo(2);
        assertThat(contar("location")).isEqualTo(4);
    }

    @Test
    void cadaCambioQuedaAuditadoConSuNombre() {
        WorkdayResponse antes = guardar(fila("A", -0.2), fila("B", -0.3)).get(0);
        List<UUID> alReves = new ArrayList<>(paradas(antes));
        Collections.reverse(alReves);

        jornada(ordenar(antes.id(), 0, alReves));
        WorkdayResponse conC = jornada(agregar(antes.id(), 1, fila("C", -0.4)));
        jornada(quitar(antes.id(), 2, paquete(conC, "C")));

        for (String accion : List.of("REORDENAR_PARADAS", "AGREGAR_PAQUETE", "QUITAR_PAQUETE")) {
            esperarAuditoria(
                    "action = '"
                            + accion
                            + "' AND entity_type = 'workdays' AND entity_id = '"
                            + antes.id()
                            + "'",
                    1);
        }
    }
}
