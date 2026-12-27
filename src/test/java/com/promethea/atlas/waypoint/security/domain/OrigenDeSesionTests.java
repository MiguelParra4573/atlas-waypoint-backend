package com.promethea.atlas.waypoint.security.domain;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class OrigenDeSesionTests {

    @Test
    void elNavegadorSeRecortaA255SinCaracteresDeControl() {
        OrigenDeSesion origen =
                new OrigenDeSesion("10.0.0.7", "  Mozi\u0000lla\r\n\u202e" + "a".repeat(400));

        assertThat(origen.userAgent()).hasSize(255).startsWith("Mozillaaaa");
    }

    @Test
    void noParteUnCaracterDeDosUnidades() {
        OrigenDeSesion origen = new OrigenDeSesion(null, "a".repeat(254) + "\uD83D\uDE00");

        assertThat(origen.userAgent()).isEqualTo("a".repeat(254));
    }

    @Test
    void loVacioQuedaNulo() {
        OrigenDeSesion origen = new OrigenDeSesion(" ", "\t\n");

        assertThat(origen.ip()).isNull();
        assertThat(origen.userAgent()).isNull();
    }
}
