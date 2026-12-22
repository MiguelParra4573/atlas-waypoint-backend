package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class ImeisTests {

    @ParameterizedTest
    @ValueSource(strings = {"490154203237518", "356938035643809", "49-015420-323751-8"})
    void aceptaImeiConLuhnValido(String imei) {
        assertThat(Imeis.esValido(imei)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "490154203237519",
                "49015420323751",
                "4901542032375180",
                "49015420323751A"
            })
    void rechazaLuhnIncorrectoLongitudOLetras(String imei) {
        assertThat(Imeis.esValido(imei)).isFalse();
    }
}
