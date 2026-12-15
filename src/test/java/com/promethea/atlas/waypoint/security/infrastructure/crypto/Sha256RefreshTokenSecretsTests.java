package com.promethea.atlas.waypoint.security.infrastructure.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class Sha256RefreshTokenSecretsTests {

    private final Sha256RefreshTokenSecrets secretos = new Sha256RefreshTokenSecrets();

    @Test
    void cadaTokenEsDistinto() {
        String uno = secretos.generar();
        String dos = secretos.generar();

        assertThat(uno).isNotEqualTo(dos);
        assertThat(uno).hasSize(43).matches("[A-Za-z0-9_-]+");
        assertThat(dos).hasSize(43);
    }

    @Test
    void laHuellaEsEstableYNoEsElToken() {
        String huella = secretos.huella("abc");

        assertThat(secretos.huella("abc")).isEqualTo(huella);
        assertThat(huella)
                .hasSize(64)
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
        assertThat(secretos.huella("abd")).isNotEqualTo(huella);
    }
}
