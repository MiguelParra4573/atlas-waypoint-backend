package com.promethea.atlas.waypoint.fleet.application;

import java.time.Instant;

/** El último envío no aceptado de un GPS, con la hora de recepción en el servidor. */
public record RechazoDeDispositivo(Instant en, MotivoDeRechazo motivo) {}
