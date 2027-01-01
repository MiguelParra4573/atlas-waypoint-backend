package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

class PanelDeIndicadoresTests {

    private static List<AjusteDeIndicador> todos(boolean visible) {
        return new ArrayList<>(
                Arrays.stream(Indicador.values())
                        .map(i -> new AjusteDeIndicador(i, visible, null))
                        .toList());
    }

    @Test
    void conservaElOrdenRecibido() {
        List<AjusteDeIndicador> ajustes = todos(true).reversed();

        assertThat(new PanelDeIndicadores(ajustes).ajustes()).containsExactlyElementsOf(ajustes);
    }

    @Test
    void rechazaUnoRepetidoOUnoQueFalta() {
        List<AjusteDeIndicador> repetido = todos(true);
        repetido.add(repetido.getFirst());
        List<AjusteDeIndicador> incompleto = todos(true);
        incompleto.removeLast();

        assertThatThrownBy(() -> new PanelDeIndicadores(repetido)).hasMessageContaining("repetido");
        assertThatThrownBy(() -> new PanelDeIndicadores(incompleto)).hasMessageContaining("todos");
        assertThatThrownBy(() -> new PanelDeIndicadores(List.of())).hasMessageContaining("todos");
    }

    @Test
    void exigeAlMenosUnoVisible() {
        assertThatThrownBy(() -> new PanelDeIndicadores(todos(false)))
                .isInstanceOf(IndicadoresInvalidosException.class)
                .hasMessageContaining("visible");
    }

    @ParameterizedTest
    @ValueSource(doubles = {-0.01, 100.01, Double.NaN})
    void rechazaUnPorcentajeImposible(double meta) {
        assertThatThrownBy(() -> new AjusteDeIndicador(Indicador.ENTREGAS_A_TIEMPO, true, meta))
                .isInstanceOf(IndicadoresInvalidosException.class);
    }

    @Test
    void unConteoSiPasaDeCien() {
        assertThat(new AjusteDeIndicador(Indicador.KM_RECORRIDOS, true, 2500.0).meta())
                .isEqualTo(2500.0);
    }
}
