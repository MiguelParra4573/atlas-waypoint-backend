package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;

class CedulasTests {

    /**
     * Genera una cédula válida: provincia, tercer dígito y ocho dígitos libres más el verificador.
     */
    static String generar(String nueveDigitos) {
        int[] coeficientes = {2, 1, 2, 1, 2, 1, 2, 1, 2};
        int suma = 0;
        for (int i = 0; i < 9; i++) {
            int producto = (nueveDigitos.charAt(i) - '0') * coeficientes[i];
            suma += producto > 9 ? producto - 9 : producto;
        }
        return nueveDigitos + (10 - suma % 10) % 10;
    }

    @ParameterizedTest
    @ValueSource(strings = {"1710034065", "171003406-5", " 1710034065 "})
    void aceptaLaCedulaDeLaFicha(String cedula) {
        assertThat(Cedulas.esValida(cedula)).isTrue();
    }

    @ParameterizedTest
    @ValueSource(strings = {"010000000", "170003000", "300000000", "240000000", "090123456"})
    void aceptaCedulasGeneradasPorElAlgoritmo(String base) {
        assertThat(Cedulas.esValida(generar(base))).isTrue();
    }

    @ParameterizedTest
    @NullSource
    @ValueSource(
            strings = {
                "",
                "1710034066",
                "171003406",
                "17100340650",
                "17100A4065",
                "0010034065",
                "2510034065",
                "3110034065"
            })
    void rechazaVerificadorLongitudOProvinciaInvalidos(String cedula) {
        assertThat(Cedulas.esValida(cedula)).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"176000000", "179000000"})
    void rechazaTercerDigitoMayorOIgualASeisAunqueElVerificadorCuadre(String base) {
        assertThat(Cedulas.esValida(generar(base))).isFalse();
    }

    @ParameterizedTest
    @ValueSource(strings = {"171003406-5", "171 003 4065"})
    void normalizaEspaciosYGuiones(String cedula) {
        assertThat(Cedulas.normalizar(cedula)).isEqualTo("1710034065");
    }
}
