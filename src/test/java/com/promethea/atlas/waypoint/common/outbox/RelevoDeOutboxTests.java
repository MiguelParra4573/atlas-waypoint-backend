package com.promethea.atlas.waypoint.common.outbox;

import static org.assertj.core.api.Assertions.assertThat;

import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.junit.jupiter.api.Test;
import org.springframework.transaction.reactive.TransactionCallback;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El relé con un outbox y un broker en memoria: orden, marca, errores y reintento. */
class RelevoDeOutboxTests {

    private static final Instant AHORA = Instant.parse("2026-12-20T10:00:00Z");

    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final OutboxStoreEnMemoria store = new OutboxStoreEnMemoria();
    private final BrokerEnMemoria broker = new BrokerEnMemoria();
    private final OutboxProperties propiedades =
            new OutboxProperties(
                    true,
                    Duration.ofMillis(500),
                    10,
                    Duration.ofDays(7),
                    "alerts.events",
                    "deliveries.events");
    private final RelevoDeOutbox relevo =
            new RelevoDeOutbox(
                    store,
                    broker,
                    new TransaccionSinEfecto(),
                    propiedades,
                    Clock.fixed(AHORA, ZoneOffset.UTC),
                    metricas);

    private OutboxMensaje alerta(String clave, String payload) {
        return OutboxMensaje.nuevo(
                OutboxMensaje.ALERT, UUID.randomUUID(), "ALERT_CREATED", clave, payload);
    }

    private OutboxMensaje entrega(String clave, String payload) {
        return OutboxMensaje.nuevo(
                OutboxMensaje.DELIVERY,
                UUID.randomUUID(),
                "DELIVERY_STATUS_CHANGED",
                clave,
                payload);
    }

    @Test
    void publicaEnOrdenAlTopicDeSuAgregadoConSuClave() {
        OutboxMensaje a = alerta("v1", "a");
        OutboxMensaje e = entrega("v1", "e");
        store.agregar(a);
        store.agregar(e);

        StepVerifier.create(relevo.pasada()).expectNext(2).verifyComplete();

        assertThat(broker.enviados)
                .containsExactly(
                        new Envio("alerts.events", "v1", "a", a.id()),
                        new Envio("deliveries.events", "v1", "e", e.id()));
        assertThat(store.publicadas).containsOnlyKeys(a.id(), e.id());
        assertThat(store.publicadas.get(a.id())).isEqualTo(OffsetDateTime.now(clock()));
    }

    @Test
    void sinPendientesNoHaceNada() {
        StepVerifier.create(relevo.pasada()).expectNext(0).verifyComplete();

        assertThat(broker.enviados).isEmpty();
    }

    @Test
    void tomaSoloUnLoteYElRestoEnLaSiguientePasada() {
        for (int i = 0; i < 12; i++) {
            store.agregar(alerta("v" + i, "p" + i));
        }

        StepVerifier.create(relevo.pasada()).expectNext(10).verifyComplete();
        StepVerifier.create(relevo.pasada()).expectNext(2).verifyComplete();

        assertThat(broker.enviados).hasSize(12);
        assertThat(store.publicadas).hasSize(12);
    }

    @Test
    void siKafkaFallaGuardaElErrorYDejaLaFilaPendiente() {
        OutboxMensaje a = alerta("v1", "a");
        store.agregar(a);
        broker.fallar = true;

        StepVerifier.create(relevo.pasada()).expectNext(0).verifyComplete();

        assertThat(store.publicadas).isEmpty();
        assertThat(store.errores.get(a.id())).contains("kafka caído");
    }

    @Test
    void alVolverKafkaSePublicaTodoYElErrorSeLimpia() {
        OutboxMensaje a = alerta("v1", "a");
        store.agregar(a);
        broker.fallar = true;
        relevo.pasada().block();
        broker.fallar = false;

        StepVerifier.create(relevo.pasada()).expectNext(1).verifyComplete();

        assertThat(store.publicadas).containsKey(a.id());
        assertThat(store.errores).doesNotContainKey(a.id());
    }

    @Test
    void unaFilaFallidaDetieneSoloLaClaveDeEsaPasada() {
        OutboxMensaje primera = alerta("v1", "malo");
        OutboxMensaje segundaDelMismo = alerta("v1", "siguiente");
        OutboxMensaje deOtro = alerta("v2", "ok");
        store.agregar(primera);
        store.agregar(segundaDelMismo);
        store.agregar(deOtro);
        broker.fallarSi = "malo";

        StepVerifier.create(relevo.pasada()).expectNext(1).verifyComplete();

        assertThat(store.publicadas).containsOnlyKeys(deOtro.id());
        assertThat(broker.enviados).extracting(Envio::payload).containsExactly("malo", "ok");
    }

    @Test
    void purgaLasPublicadasViejasUnaVezPorHora() {
        store.agregar(alerta("v1", "a"));

        relevo.pasada().block();
        relevo.pasada().block();

        assertThat(store.purgas).containsExactly(OffsetDateTime.now(clock()).minusDays(7));
    }

    @Test
    void elGaugeReflejaLasFilasQueQuedanPendientes() {
        for (int i = 0; i < 12; i++) {
            store.agregar(alerta("v" + i, "p" + i));
        }

        relevo.pasada().block();
        assertThat(metricas.get("waypoint.outbox.pendientes").gauge().value()).isEqualTo(2d);

        relevo.pasada().block();
        assertThat(metricas.get("waypoint.outbox.pendientes").gauge().value()).isZero();
    }

    private static Clock clock() {
        return Clock.fixed(AHORA, ZoneOffset.UTC);
    }

    record Envio(String topic, String clave, String payload, UUID eventId) {}

    static class BrokerEnMemoria implements EnvioDeOutbox {
        final List<Envio> enviados = new ArrayList<>();
        boolean fallar;
        String fallarSi = "";

        @Override
        public Mono<Void> enviar(String topic, String clave, String payload, UUID eventId) {
            if (fallar || payload.equals(fallarSi)) {
                enviados.add(new Envio(topic, clave, payload, eventId));
                return Mono.error(new IllegalStateException("kafka caído"));
            }
            enviados.add(new Envio(topic, clave, payload, eventId));
            return Mono.empty();
        }
    }

    static class OutboxStoreEnMemoria implements OutboxStore {
        final List<OutboxMensaje> filas = new ArrayList<>();
        final Map<UUID, OffsetDateTime> publicadas = new ConcurrentHashMap<>();
        final Map<UUID, String> errores = new ConcurrentHashMap<>();
        final List<OffsetDateTime> purgas = new ArrayList<>();

        void agregar(OutboxMensaje fila) {
            filas.add(fila);
        }

        @Override
        public Mono<Void> registrar(OutboxMensaje mensaje) {
            filas.add(mensaje);
            return Mono.empty();
        }

        @Override
        public Flux<OutboxMensaje> pendientes(int limite) {
            Set<UUID> ya = new HashSet<>(publicadas.keySet());
            return Flux.fromIterable(filas).filter(f -> !ya.contains(f.id())).take(limite);
        }

        @Override
        public Mono<Void> marcarPublicada(UUID id, OffsetDateTime momento) {
            publicadas.put(id, momento);
            errores.remove(id);
            return Mono.empty();
        }

        @Override
        public Mono<Void> registrarError(UUID id, String error) {
            errores.put(id, error);
            return Mono.empty();
        }

        @Override
        public Mono<Long> contarPendientes() {
            return Mono.fromSupplier(
                    () -> filas.stream().filter(f -> !publicadas.containsKey(f.id())).count());
        }

        @Override
        public Mono<Long> purgarPublicadasAntesDe(OffsetDateTime limite) {
            purgas.add(limite);
            return Mono.just(0L);
        }
    }

    /** Un operador que no abre transacción: el relé solo necesita que ejecute lo que le pasan. */
    static class TransaccionSinEfecto implements TransactionalOperator {
        @Override
        public <T> Flux<T> execute(TransactionCallback<T> accion) {
            throw new UnsupportedOperationException();
        }

        @Override
        public <T> Mono<T> transactional(Mono<T> mono) {
            return mono;
        }

        @Override
        public <T> Flux<T> transactional(Flux<T> flux) {
            return flux;
        }
    }
}
