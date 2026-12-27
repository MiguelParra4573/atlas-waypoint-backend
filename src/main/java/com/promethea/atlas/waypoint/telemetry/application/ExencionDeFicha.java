package com.promethea.atlas.waypoint.telemetry.application;

import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** La exención de pico y placa del vehículo, tal como la muestra el detalle. */
public record ExencionDeFicha(String reason, @Nullable LocalDate validUntil) {}
