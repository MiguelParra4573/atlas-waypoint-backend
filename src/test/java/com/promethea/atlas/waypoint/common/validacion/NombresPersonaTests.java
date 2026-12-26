package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class NombresPersonaTests {

    @ParameterizedTest
    @ValueSource(
            strings = {
                "José Ñúñez",
                "Jose\u0301 Nu\u0301n\u0303ez",
                "O'Connor",
                "O’Connor",
                "Ana-María",
                "Juan P. Pérez",
                "A"
            })
    void aceptaNombresDePersona(String nombre) {
        assertThat(NombresPersona.esValido(nombre)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "   ",
                "1234!!",
                "Juan2",
                "...",
                "-'",
                "\u0301",
                "Ana@",
                "Ana_María",
                "Ana, María",
                "Ana\tMaría"
            })
    void rechazaNumerosSimbolosONombresSinLetras(String nombre) {
        assertThat(NombresPersona.esValido(nombre)).isFalse();
    }
}
