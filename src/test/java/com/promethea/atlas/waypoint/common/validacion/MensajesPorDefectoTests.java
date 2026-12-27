package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.Validation;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Las validaciones sin mensaje propio responden en español, no con el texto de la librería. */
class MensajesPorDefectoTests {

    record Datos(
            @NotBlank String nombre,
            @Size(max = 5) String corto,
            @Size(min = 2, max = 5) String rango) {}

    @Test
    void losMensajesPorDefectoEstanEnEspanol() {
        try (var fabrica = Validation.buildDefaultValidatorFactory()) {
            List<String> mensajes =
                    fabrica.getValidator().validate(new Datos("", "abcdefg", "a")).stream()
                            .map(v -> v.getMessage())
                            .toList();

            assertThat(mensajes)
                    .containsExactlyInAnyOrder(
                            "Este campo es obligatorio",
                            "Admite como máximo 5 caracteres",
                            "Debe tener entre 2 y 5 caracteres");
        }
    }
}
