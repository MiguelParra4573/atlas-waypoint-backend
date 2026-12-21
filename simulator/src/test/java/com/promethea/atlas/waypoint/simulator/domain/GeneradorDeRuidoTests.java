package com.promethea.atlas.waypoint.simulator.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class GeneradorDeRuidoTests {

    /** Probabilidades altas para que en mil lecturas salgan todos los tipos. */
    private static final ConfiguracionDeRuido MUCHO_RUIDO =
            new ConfiguracionDeRuido(0.1, 0.1, 0.1, 0.1, 90, 4, 6);

    @Test
    void mismaSemillaMismaSecuencia() {
        List<RuidoDecidido> primera = mil(new GeneradorDeRuido(42, MUCHO_RUIDO));
        List<RuidoDecidido> segunda = mil(new GeneradorDeRuido(42, MUCHO_RUIDO));
        List<RuidoDecidido> otraSemilla = mil(new GeneradorDeRuido(43, MUCHO_RUIDO));

        assertThat(segunda).isEqualTo(primera);
        assertThat(otraSemilla).isNotEqualTo(primera);
    }

    @Test
    void aparecenLosCincoTipos() {
        Set<TipoDeRuido> vistos = EnumSet.noneOf(TipoDeRuido.class);
        mil(new GeneradorDeRuido(42, MUCHO_RUIDO)).forEach(ruido -> vistos.add(ruido.tipo()));

        assertThat(vistos).containsExactlyInAnyOrder(TipoDeRuido.values());
    }

    @Test
    void unExcesoDuraLasLecturasConfiguradas() {
        GeneradorDeRuido generador =
                new GeneradorDeRuido(1, new ConfiguracionDeRuido(1, 0, 0, 0, 90, 4, 6));

        List<RuidoDecidido> cinco = new ArrayList<>();
        for (int i = 0; i < 5; i++) {
            cinco.add(generador.siguiente());
        }

        assertThat(cinco).allMatch(r -> r.tipo() == TipoDeRuido.EXCESO_DE_VELOCIDAD);
        assertThat(cinco)
                .extracting(RuidoDecidido::empieza)
                .containsExactly(true, false, false, false, true);
    }

    @Test
    void laEsperaQuedaEntreLosLimites() {
        GeneradorDeRuido generador = new GeneradorDeRuido(42, MUCHO_RUIDO);

        for (int i = 0; i < 1000; i++) {
            assertThat(generador.siguienteEspera(2000, 5000)).isBetween(2000L, 5000L);
        }
    }

    @Test
    void configuracionInvalidaFalla() {
        assertThatThrownBy(() -> new ConfiguracionDeRuido(1.5, 0, 0, 0, 90, 1, 1))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("probabilidadExceso");
        assertThatThrownBy(() -> new ConfiguracionDeRuido(0.3, 0.3, 0.3, 0.3, 90, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConfiguracionDeRuido(0, 0, 0, 0, 0, 1, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new ConfiguracionDeRuido(0, 0, 0, 0, 90, 0, 1))
                .isInstanceOf(IllegalArgumentException.class);
    }

    private static List<RuidoDecidido> mil(GeneradorDeRuido generador) {
        List<RuidoDecidido> lista = new ArrayList<>();
        for (int i = 0; i < 1000; i++) {
            lista.add(generador.siguiente());
        }
        return lista;
    }
}
