package com.promethea.atlas.waypoint.simulator.domain;

import java.util.List;

/**
 * El resultado de mover un vehículo una vez.
 *
 * @param aPublicar en orden de envío: vacía si la lectura quedó retenida por desorden, dos si hubo
 *     duplicado o si sale una retenida
 * @param desordenada true si en este paso sale una lectura retenida, después de una más nueva
 */
public record Paso(RuidoDecidido ruido, List<Lectura> aPublicar, boolean desordenada) {}
