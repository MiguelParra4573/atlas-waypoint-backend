package com.promethea.atlas.waypoint.common.seguridad;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class TokenDeIngestaTests {

    @Test
    void generaTreintaYDosBytesEnBase64UrlSinRelleno() {
        String token = TokenDeIngesta.generar();

        assertThat(token).matches("[A-Za-z0-9_-]{43}");
    }

    @Test
    void dosTokensNuncaCoinciden() {
        Set<String> vistos = new HashSet<>();
        for (int i = 0; i < 200; i++) {
            assertThat(vistos.add(TokenDeIngesta.generar())).isTrue();
        }
    }

    @Test
    void elHashEsSha256ConocidoEnHexadecimal() {
        assertThat(TokenDeIngesta.hash("abc"))
                .isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad");
    }

    @Test
    void coincideSoloConElTokenDelHash() {
        String hash = TokenDeIngesta.hash("secreto");

        assertThat(TokenDeIngesta.coincide("secreto", hash)).isTrue();
        assertThat(TokenDeIngesta.coincide("Secreto", hash)).isFalse();
        assertThat(TokenDeIngesta.coincide("secreto", "corto")).isFalse();
    }
}
