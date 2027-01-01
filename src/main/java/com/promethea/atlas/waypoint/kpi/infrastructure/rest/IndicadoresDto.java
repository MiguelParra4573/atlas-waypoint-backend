package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.kpi.domain.AjusteDeIndicador;
import com.promethea.atlas.waypoint.kpi.domain.Indicador;
import com.promethea.atlas.waypoint.kpi.domain.PanelDeIndicadores;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.jspecify.annotations.Nullable;

/** Cuerpo y respuesta de {@code /kpi-settings}: la lista va en el orden en que se ve. */
public record IndicadoresDto(@NotNull @Valid List<@NotNull Ajuste> indicators) {

    /**
     * Un indicador de la lista.
     *
     * @param target en la unidad del indicador; nulo es "sin meta"
     */
    public record Ajuste(
            @NotBlank String code, @NotNull Boolean visible, @Nullable Double target) {}

    static IndicadoresDto desde(PanelDeIndicadores panel) {
        return new IndicadoresDto(
                panel.ajustes().stream()
                        .map(a -> new Ajuste(a.indicador().name(), a.visible(), a.meta()))
                        .toList());
    }

    List<AjusteDeIndicador> aAjustes() {
        return indicators.stream()
                .map(
                        a ->
                                new AjusteDeIndicador(
                                        Indicador.desdeCodigo(a.code()), a.visible(), a.target()))
                .toList();
    }
}
