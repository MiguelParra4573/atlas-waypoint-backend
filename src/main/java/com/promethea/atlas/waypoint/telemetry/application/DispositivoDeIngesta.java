package com.promethea.atlas.waypoint.telemetry.application;

import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Lo que la ingesta HTTP necesita saber de un dispositivo GPS registrado. */
public record DispositivoDeIngesta(
        String imei, boolean activo, @Nullable UUID vehicleId, @Nullable String tokenHash) {}
