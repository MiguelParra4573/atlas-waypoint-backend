package com.promethea.atlas.waypoint.kpi.domain;

import org.jspecify.annotations.Nullable;

/**
 * Lo que dicen las alertas que se abrieron en el rango.
 *
 * @param minutosParaReconocer promedio de las ya reconocidas; nulo si no hay ninguna, que no es lo
 *     mismo que reconocerlas al instante
 */
public record ResumenDeAlertas(
        long excesosDeVelocidad, long salidasDeZona, @Nullable Double minutosParaReconocer) {}
