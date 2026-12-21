package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.telemetry.domain.EventoDeFlota;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;

/**
 * Puerto del canal en memoria por el que la ingesta y los demás procesos avisan cambios, y del que
 * lee el stream SSE (P11). Quien publica no sabe quién escucha, y quien escucha no sabe quién
 * publica.
 *
 * <p>{@link #publicar} nunca bloquea: un oyente lento pierde eventos, pero no frena la ingesta.
 * {@link #suscribir} devuelve un Flux que no termina; con {@code ultimoId} (el Last-Event-ID del
 * navegador) reenvía primero lo posterior a ese id que siga en la ventana de 30 s (G-WPT-039).
 */
public interface EventosDeFlota {

    void publicar(EventoDeFlota evento);

    Flux<EventoDeFlota> suscribir(@Nullable Long ultimoId);
}
