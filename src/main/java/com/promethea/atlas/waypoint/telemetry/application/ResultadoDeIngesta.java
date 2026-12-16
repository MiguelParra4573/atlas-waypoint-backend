package com.promethea.atlas.waypoint.telemetry.application;

/** Qué pasó con una lectura válida. Los fallos no son un resultado: salen como excepción. */
public enum ResultadoDeIngesta {
    /** Fila nueva en {@code position}. */
    ACEPTADA,
    /** Ya había una fila con el mismo {@code (vehicleId, ts)}: se descarta sin error. */
    DUPLICADA
}
