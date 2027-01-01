package com.promethea.atlas.waypoint.kpi.domain;

import org.jspecify.annotations.Nullable;

/**
 * Cómo se muestra un indicador.
 *
 * @param meta en la unidad del indicador; nula si no tiene, y entonces se ve sin color
 */
public record AjusteDeIndicador(Indicador indicador, boolean visible, @Nullable Double meta) {

    public AjusteDeIndicador {
        if (meta != null && !indicador.admite(meta)) {
            throw new IndicadoresInvalidosException(
                    String.format(
                            "La meta de %s va de 0 a %.0f", indicador, indicador.metaMaxima()));
        }
    }
}
