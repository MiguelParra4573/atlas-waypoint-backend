package com.promethea.atlas.waypoint.fleet.application;

import java.time.Instant;
import org.jspecify.annotations.Nullable;

/** Los datos de una lectura aceptada que se muestran al probar la conexión de un GPS. */
public record LecturaAceptada(
        Instant horaDelEquipo,
        double lat,
        double lon,
        double speedKmh,
        @Nullable Double precisionM) {}
