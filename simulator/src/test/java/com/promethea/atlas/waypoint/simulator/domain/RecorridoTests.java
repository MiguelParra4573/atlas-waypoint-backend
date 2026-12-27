package com.promethea.atlas.waypoint.simulator.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.within;

import java.util.List;
import org.junit.jupiter.api.Test;

class RecorridoTests {

    private static final PuntoDeRuta ORIGEN = new PuntoDeRuta(0, 0);
    private static final PuntoDeRuta NORTE = new PuntoDeRuta(1, 0);
    private static final PuntoDeRuta ESTE = new PuntoDeRuta(0, 1);
    private static final Ruta HACIA_EL_NORTE = new Ruta("norte", List.of(ORIGEN, NORTE));
    private static final Ruta CIRCUITO = new Ruta("circuito", List.of(ORIGEN, NORTE, ESTE, ORIGEN));

    @Test
    void laDistanciaDeUnGradoDeLatitud() {
        assertThat(Recorrido.distanciaMetros(ORIGEN, NORTE)).isCloseTo(111_195, within(10.0));
    }

    @Test
    void elRumboHaciaElEsteEs90() {
        assertThat(Recorrido.rumboGrados(ORIGEN, ESTE)).isCloseTo(90, within(0.01));
        assertThat(Recorrido.rumboGrados(ORIGEN, NORTE)).isCloseTo(0, within(0.01));
    }

    @Test
    void avanzaLaMitadDelTramo() {
        Recorrido recorrido = new Recorrido(HACIA_EL_NORTE);

        recorrido.avanzar(Recorrido.distanciaMetros(ORIGEN, NORTE) / 2);

        assertThat(recorrido.posicion().lat()).isCloseTo(0.5, within(0.001));
        assertThat(recorrido.posicion().lon()).isCloseTo(0, within(0.001));
        assertThat(recorrido.rumbo()).isCloseTo(0, within(0.01));
    }

    @Test
    void alLlegarAlFinalVuelvePorLaMismaRuta() {
        Recorrido recorrido = new Recorrido(HACIA_EL_NORTE);

        recorrido.avanzar(Recorrido.distanciaMetros(ORIGEN, NORTE) * 1.5);

        assertThat(recorrido.posicion().lat()).isCloseTo(0.5, within(0.001));
        assertThat(recorrido.rumbo()).isCloseTo(180, within(0.01));
    }

    @Test
    void enUnCircuitoCerradoSigueSiempreAdelante() {
        Recorrido recorrido = new Recorrido(CIRCUITO);
        double lado = Recorrido.distanciaMetros(ORIGEN, NORTE);
        double vuelta =
                lado
                        + Recorrido.distanciaMetros(NORTE, ESTE)
                        + Recorrido.distanciaMetros(ESTE, ORIGEN);

        recorrido.avanzar(vuelta - lado / 2);

        assertThat(recorrido.posicion().lat()).isCloseTo(0, within(0.001));
        assertThat(recorrido.posicion().lon()).isCloseTo(0.5, within(0.001));
        assertThat(recorrido.rumbo()).isCloseTo(270, within(0.01));

        recorrido.avanzar(lado);

        assertThat(recorrido.posicion().lat()).isCloseTo(0.5, within(0.001));
        assertThat(recorrido.posicion().lon()).isCloseTo(0, within(0.001));
        assertThat(recorrido.rumbo()).isCloseTo(0, within(0.01));
    }

    @Test
    void saleDesdeUnaFraccionDelCircuito() {
        // La abierta mide ida y vuelta: a tres cuartos va por la mitad de la vuelta.
        Recorrido recorrido = new Recorrido(HACIA_EL_NORTE, 0.75);

        assertThat(recorrido.posicion().lat()).isCloseTo(0.5, within(0.001));
        assertThat(recorrido.rumbo()).isCloseTo(180, within(0.01));
        assertThat(new Recorrido(CIRCUITO, 0).posicion()).isEqualTo(ORIGEN);
    }

    @Test
    void laSalidaVaDeCeroAUno() {
        assertThatThrownBy(() -> new Recorrido(CIRCUITO, 1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Recorrido(CIRCUITO, -0.1))
                .isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new Recorrido(CIRCUITO, Double.NaN))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void sinMetrosNoSeMueve() {
        Recorrido recorrido = new Recorrido(HACIA_EL_NORTE);

        recorrido.avanzar(0);

        assertThat(recorrido.posicion()).isEqualTo(ORIGEN);
    }
}
