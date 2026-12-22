package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class PlacasTests {

    @ParameterizedTest
    @ValueSource(strings = {"PBA-1234", "ABC-123", "abc-123", "  gbc-0001 ", "XAA-999"})
    void aceptaPlacasConProvinciaVigente(String placa) {
        assertThat(Placas.esValida(placa)).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "abc 12",
                "ABC123",
                "ABC-12",
                "ABC-12345",
                "ZZ-123",
                "1BC-123",
                "DBC-123",
                "FBC-123",
                "AB1-123",
                "ABC--123",
                "ABC-12A"
            })
    void rechazaFormatoLibreOProvinciaInexistente(String placa) {
        assertThat(Placas.esValida(placa)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abc-123", "  abc-123  ", "ABC-123"})
    void normalizaAMayusculasYRecorta(String placa) {
        assertThat(Placas.normalizar(placa)).isEqualTo("ABC-123");
    }

    @ParameterizedTest
    @NullSource
    void normalizarNuloDevuelveNulo(String placa) {
        assertThat(Placas.normalizarONulo(placa)).isNull();
    }
}
