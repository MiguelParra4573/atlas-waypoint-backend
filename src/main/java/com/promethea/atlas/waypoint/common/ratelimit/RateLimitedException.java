package com.promethea.atlas.waypoint.common.ratelimit;

import java.time.Duration;

/** Se superó el tope de una ventana: el handler responde 429 con {@code Retry-After}. */
public class RateLimitedException extends RuntimeException {

    private final Duration reintentarEn;

    public RateLimitedException(Duration reintentarEn) {
        super(
                "Demasiadas solicitudes. Espera "
                        + reintentarEn.toSeconds()
                        + " segundos e inténtalo de nuevo.");
        this.reintentarEn = reintentarEn;
    }

    public Duration reintentarEn() {
        return reintentarEn;
    }
}
