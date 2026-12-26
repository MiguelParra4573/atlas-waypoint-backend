package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.common.validacion.CoordenadaEcuador.Eje;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Las anotaciones pasan por Bean Validation de verdad: nulos, blancos y nombre del campo. */
class AnotacionesDeValidacionTests {

    record Muestra(
            @Placa @Nullable String placa,
            @Cedula @Nullable String cedula,
            @Imei @Nullable String imei,
            @NombrePersona @Nullable String nombre,
            @CoordenadaEcuador(eje = Eje.LATITUD) double lat,
            @CoordenadaEcuador(eje = Eje.LONGITUD) @Nullable Double lon) {}

    private final Validator validador = Validation.buildDefaultValidatorFactory().getValidator();

    private List<String> camposInvalidos(Muestra muestra) {
        return validador.validate(muestra).stream()
                .map(v -> v.getPropertyPath().toString())
                .sorted()
                .collect(Collectors.toList());
    }

    @Test
    void datosValidosNoDanErrores() {
        Muestra muestra =
                new Muestra(
                        "pba-1234", "1710034065", "490154203237518", "José Ñúñez", -0.18, -78.47);

        assertThat(validador.validate(muestra)).isEmpty();
    }

    @Test
    void nulosYBlancosSeDejanAlNotBlank() {
        assertThat(validador.validate(new Muestra(null, null, null, null, 0, null))).isEmpty();
        assertThat(validador.validate(new Muestra(" ", "", "  ", " ", 0, null))).isEmpty();
    }

    @Test
    void cadaCampoInvalidoSaleConSuNombre() {
        Muestra muestra =
                new Muestra("abc 12", "1710034066", "490154203237519", "Juan2", 4.6, -74.0);

        assertThat(camposInvalidos(muestra))
                .containsExactly("cedula", "imei", "lat", "lon", "nombre", "placa");
    }

    @Test
    void elMensajeDiceElFormatoEsperado() {
        Set<String> mensajes =
                validador.validate(new Muestra("abc 12", null, null, null, 0, null)).stream()
                        .map(v -> v.getMessage())
                        .collect(Collectors.toSet());

        assertThat(mensajes).singleElement().asString().contains("ABC-123");
    }
}
