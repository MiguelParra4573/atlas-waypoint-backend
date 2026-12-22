package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Recuerda los últimos {@code capacidad} ids de evento vistos. El outbox entrega al menos una vez:
 * un mismo evento puede llegar dos veces, y el stream no debe emitirlo dos veces. En memoria y por
 * instancia: al reiniciar se olvida, y un duplicado en ese borde lo descarta el cliente por {@code
 * id} y estado.
 */
final class DeduplicadorDeEventos {

    private final Map<String, Boolean> vistos;

    DeduplicadorDeEventos(int capacidad) {
        this.vistos =
                new LinkedHashMap<>() {
                    @Override
                    protected boolean removeEldestEntry(Map.Entry<String, Boolean> masVieja) {
                        return size() > capacidad;
                    }
                };
    }

    /** {@code true} la primera vez que ve el id; {@code false} si ya lo había visto. */
    synchronized boolean primeraVez(String id) {
        return vistos.put(id, Boolean.TRUE) == null;
    }
}
