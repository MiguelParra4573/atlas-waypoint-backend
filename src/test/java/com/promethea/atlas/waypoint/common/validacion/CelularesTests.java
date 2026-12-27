package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.junit.jupiter.params.provider.ValueSource;

class CelularesTests {

    record Muestra(@Celular String celular) {}

    @ParameterizedTest
    @CsvSource({
        "0991234567,0991234567",
        "099 123 4567,0991234567",
        "099-123-4567,0991234567",
        "+593991234567,0991234567",
        "+593 99 123 4567,0991234567"
    })
    void seGuardaSiempreConElCeroInicial(String escrito, String guardado) {
        assertThat(Celulares.esValido(escrito)).isTrue();
        assertThat(Celulares.normalizar(escrito)).isEqualTo(guardado);
    }

    @ParameterizedTest
    @ValueSource(
            strings = {
                "022345678",
                "099123456",
                "09912345678",
                "593991234567",
                "+5930991234567",
                "+1 991234567",
                "09912345a7"
            })
    void rechazaLoQueNoEsUnCelular(String escrito) {
        assertThat(Celulares.esValido(escrito)).isFalse();
    }

    @Test
    void elBlancoEsOpcionalYQuedaNulo() {
        assertThat(Celulares.normalizarONulo(null)).isNull();
        assertThat(Celulares.normalizarONulo("  ")).isNull();
        try (var fabrica = Validation.buildDefaultValidatorFactory()) {
            assertThat(fabrica.getValidator().validate(new Muestra(" "))).isEmpty();
            assertThat(fabrica.getValidator().validate(new Muestra("123")))
                    .singleElement()
                    .satisfies(v -> assertThat(v.getMessage()).contains("09"));
        }
    }
}
