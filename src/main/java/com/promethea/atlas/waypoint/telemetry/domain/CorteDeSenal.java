package com.promethea.atlas.waypoint.telemetry.domain;

import java.time.OffsetDateTime;

/** La hora de la última lectura antes de un corte de señal y la de la primera después. */
public record CorteDeSenal(OffsetDateTime desde, OffsetDateTime hasta) {}
