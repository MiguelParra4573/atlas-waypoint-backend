package com.promethea.atlas.waypoint.common;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class PageParamsTests {

    @Test
    void unSizeMayorA200SeRecortaA200() {
        PageParams pageParams = new PageParams(0, 500);
        assertThat(pageParams.size()).isEqualTo(PageParams.TAMANO_MAXIMO);
    }

    @Test
    void unSizeMenorA1SeLlevaA1() {
        PageParams pageParams = new PageParams(0, 0);
        assertThat(pageParams.size()).isEqualTo(1);

        PageParams pageParams2 = new PageParams(0, -5);
        assertThat(pageParams2.size()).isEqualTo(1);
    }

    @Test
    void unaPaginaNegativaSeLlevaACero() {
        PageParams pageParams = new PageParams(-1, 10);
        assertThat(pageParams.page()).isEqualTo(0);
    }

    @Test
    void elDesplazamientoEsPaginaPorTamano() {
        PageParams pageParams = new PageParams(3, 50);
        assertThat(pageParams.desplazamiento()).isEqualTo(150);
    }
}
