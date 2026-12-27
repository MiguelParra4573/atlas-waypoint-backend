package com.promethea.atlas.waypoint.fleet.application;

import java.time.Instant;

/**
 * La última lectura aceptada de un GPS.
 *
 * @param recibida hora de recepción en el servidor, no la del equipo
 */
public record SenalDeDispositivo(Instant recibida, FuenteDeSenal fuente, LecturaAceptada lectura) {}
