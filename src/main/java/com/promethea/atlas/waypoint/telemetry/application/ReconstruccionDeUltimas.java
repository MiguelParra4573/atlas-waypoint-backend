package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Reconstruye la última posición de cada vehículo en Redis desde {@code position} (P10, G-WPT-009).
 * Se dispara al arrancar, si Redis está vacío, y cuando el snapshot encuentra Redis vacío.
 *
 * <p>Una sola reconstrucción a la vez (G-WPT-038): las peticiones que llegan mientras corre se
 * suman a la misma y reciben su resultado, en vez de lanzar cada una su barrido de {@code
 * position}. Cuando termina, la siguiente que la pida empieza otra. No pisa una posición más nueva
 * que ya esté en Redis: escribe con la escritura condicional por {@code ts} (G-WPT-019).
 */
@Service
public class ReconstruccionDeUltimas {

    private static final Logger log = LoggerFactory.getLogger(ReconstruccionDeUltimas.class);

    private final UltimasPosiciones cache;
    private final UltimasDelHistorial historial;
    private final AtomicReference<Mono<List<UltimaPosicion>>> enCurso = new AtomicReference<>();

    public ReconstruccionDeUltimas(UltimasPosiciones cache, UltimasDelHistorial historial) {
        this.cache = cache;
        this.historial = historial;
    }

    /**
     * Reconstruye y devuelve lo leído de {@code position}, o se suma a la que ya está corriendo.
     */
    public Mono<List<UltimaPosicion>> reconstruir() {
        return Mono.defer(
                () -> {
                    Mono<List<UltimaPosicion>> nueva =
                            trabajo().doFinally(senal -> enCurso.set(null)).cache();
                    return enCurso.updateAndGet(actual -> actual != null ? actual : nueva);
                });
    }

    /**
     * Al arrancar: reconstruye solo si Redis no tiene ninguna posición. Con alguna, las claves que
     * faltan son vehículos cuyo TTL expiró, y eso es la señal de NO_SIGNAL, no un dato perdido. Un
     * fallo se anota y no tumba el arranque: el snapshot lo reintenta con la primera petición.
     */
    public Mono<Void> alArrancar() {
        return cache.todas()
                .hasElements()
                .filter(hay -> !hay)
                .flatMap(vacio -> reconstruir())
                .doOnNext(
                        lista ->
                                log.info(
                                        "Redis vacío al arrancar: {} últimas posiciones"
                                                + " reconstruidas desde position",
                                        lista.size()))
                .onErrorResume(
                        error -> {
                            log.warn("No se pudo reconstruir Redis al arrancar", error);
                            return Mono.empty();
                        })
                .then();
    }

    private Mono<List<UltimaPosicion>> trabajo() {
        // defer: armar la reconstrucción que pierde la carrera no debe consultar nada.
        return Flux.defer(historial::ultimaPorVehiculo)
                .collectList()
                .flatMap(lista -> cache.guardarTodas(lista).thenReturn(lista));
    }
}
