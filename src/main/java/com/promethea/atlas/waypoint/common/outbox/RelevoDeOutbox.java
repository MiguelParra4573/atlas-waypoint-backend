package com.promethea.atlas.waypoint.common.outbox;

import com.promethea.atlas.waypoint.common.observabilidad.NombresDeMetricas;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.concurrent.atomic.AtomicLong;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.SmartLifecycle;
import org.springframework.stereotype.Component;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * El relé de T01: cada {@code periodo} lee las filas pendientes de {@code outbox} en orden de
 * {@code created_at}, las publica con su {@code messageKey} y marca {@code published_at}.
 *
 * <p>Cada pasada es una transacción, porque {@code FOR UPDATE SKIP LOCKED} mantiene los bloqueos
 * hasta el commit: con varias instancias, dos relés no toman la misma fila. Si Kafka rechaza una
 * fila, se anota {@code last_error} y se salta el resto de las filas de la misma clave en esa
 * pasada, para no publicar un evento posterior de un vehículo antes que uno anterior; las demás
 * claves siguen. La fila queda pendiente y se reintenta en la pasada siguiente.
 *
 * <p>Entrega al menos una vez: si el proceso cae entre el envío y la marca, la fila se republica.
 */
@Component
@ConditionalOnProperty(name = "waypoint.outbox.activo", havingValue = "true", matchIfMissing = true)
public class RelevoDeOutbox implements SmartLifecycle {

    private static final Logger LOG = LoggerFactory.getLogger(RelevoDeOutbox.class);

    /** Cada cuánto se purgan las filas viejas; la purga no hace falta en cada pasada. */
    private static final Duration ENTRE_PURGAS = Duration.ofHours(1);

    private final OutboxStore store;
    private final EnvioDeOutbox envio;
    private final TransactionalOperator transaccion;
    private final OutboxProperties propiedades;
    private final Clock reloj;
    private final AtomicLong pendientes = new AtomicLong();

    private @Nullable Disposable suscripcion;
    private volatile Instant ultimaPurga = Instant.EPOCH;

    public RelevoDeOutbox(
            OutboxStore store,
            EnvioDeOutbox envio,
            TransactionalOperator transaccion,
            OutboxProperties propiedades,
            Clock reloj,
            MeterRegistry metricas) {
        metricas.gauge(NombresDeMetricas.OUTBOX_PENDIENTES, pendientes);
        this.store = store;
        this.envio = envio;
        this.transaccion = transaccion;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** Una pasada: devuelve cuántas filas quedaron publicadas. */
    public Mono<Integer> pasada() {
        return transaccion.transactional(
                store.pendientes(propiedades.tamanoLote())
                        .collectList()
                        .flatMap(this::publicar)
                        .flatMap(n -> purgar().thenReturn(n))
                        .flatMap(n -> actualizarPendientes().thenReturn(n)));
    }

    /** Un COUNT por pasada: deja en el gauge cuántas filas siguen sin publicar. */
    private Mono<Void> actualizarPendientes() {
        return store.contarPendientes().doOnNext(pendientes::set).then();
    }

    private Mono<Integer> publicar(List<OutboxMensaje> filas) {
        Set<String> bloqueadas = new HashSet<>();
        return Flux.fromIterable(filas)
                .concatMap(
                        fila ->
                                bloqueadas.contains(fila.messageKey())
                                        ? Mono.just(0)
                                        : enviar(fila)
                                                .thenReturn(1)
                                                .onErrorResume(
                                                        error -> {
                                                            bloqueadas.add(fila.messageKey());
                                                            LOG.warn(
                                                                    "outbox: no se publicó {}",
                                                                    fila.id(),
                                                                    error);
                                                            return store.registrarError(
                                                                            fila.id(),
                                                                            descripcion(error))
                                                                    .thenReturn(0);
                                                        }))
                .reduce(0, Integer::sum);
    }

    private Mono<Void> enviar(OutboxMensaje fila) {
        return envio.enviar(
                        propiedades.topicDe(fila.aggregateType()),
                        fila.messageKey(),
                        fila.payload(),
                        fila.id())
                .then(
                        Mono.defer(
                                () -> store.marcarPublicada(fila.id(), OffsetDateTime.now(reloj))));
    }

    private Mono<Void> purgar() {
        Instant ahora = reloj.instant();
        if (Duration.between(ultimaPurga, ahora).compareTo(ENTRE_PURGAS) < 0) {
            return Mono.empty();
        }
        ultimaPurga = ahora;
        return store.purgarPublicadasAntesDe(
                        OffsetDateTime.now(reloj).minus(propiedades.retencion()))
                .then();
    }

    private static String descripcion(Throwable error) {
        String texto = error.getClass().getSimpleName() + ": " + error.getMessage();
        return texto.length() > 1000 ? texto.substring(0, 1000) : texto;
    }

    @Override
    public synchronized void start() {
        if (suscripcion != null) {
            return;
        }
        suscripcion =
                Flux.interval(propiedades.periodo())
                        .onBackpressureDrop()
                        .concatMap(
                                tic ->
                                        pasada().onErrorResume(
                                                        error -> {
                                                            LOG.warn(
                                                                    "outbox: la pasada falló",
                                                                    error);
                                                            return Mono.empty();
                                                        }))
                        .subscribe();
    }

    @Override
    public synchronized void stop() {
        if (suscripcion != null) {
            suscripcion.dispose();
            suscripcion = null;
        }
    }

    @Override
    public boolean isRunning() {
        return suscripcion != null;
    }
}
