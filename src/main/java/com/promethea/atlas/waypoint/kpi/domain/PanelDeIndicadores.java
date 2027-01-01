package com.promethea.atlas.waypoint.kpi.domain;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/** Todos los indicadores del catálogo, una vez cada uno y en el orden en que se ven. */
public record PanelDeIndicadores(List<AjusteDeIndicador> ajustes) {

    public PanelDeIndicadores {
        ajustes = List.copyOf(ajustes);
        Set<Indicador> vistos = EnumSet.noneOf(Indicador.class);
        for (AjusteDeIndicador ajuste : ajustes) {
            if (!vistos.add(ajuste.indicador())) {
                throw new IndicadoresInvalidosException(
                        "El indicador " + ajuste.indicador() + " está repetido");
            }
        }
        if (vistos.size() < Indicador.values().length) {
            throw new IndicadoresInvalidosException("Deben ir todos los indicadores del catálogo");
        }
        if (ajustes.stream().noneMatch(AjusteDeIndicador::visible)) {
            throw new IndicadoresInvalidosException("Deja visible al menos un indicador");
        }
    }
}
