package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.fleet.application.DatosDeExencion;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import com.promethea.atlas.waypoint.fleet.domain.InvalidExemptionException;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.time.DateTimeException;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** {@code picoPlacaExemption} en la petición y en la respuesta. */
public record ExemptionDto(
        @NotBlank @Size(max = ExencionPicoPlaca.MOTIVO_MAXIMO) @Pattern(
                        regexp = ExencionPicoPlaca.MOTIVO_CON_CONTENIDO,
                        message = "Motivo: use al menos una letra o un número")
                String reason,
        @Nullable String validUntil) {

    public ExemptionDto {
        reason = reason == null ? null : reason.strip();
    }

    static @Nullable ExemptionDto desde(@Nullable ExencionPicoPlaca exencion) {
        if (exencion == null) {
            return null;
        }
        LocalDate hasta = exencion.validUntil();
        return new ExemptionDto(exencion.reason(), hasta == null ? null : hasta.toString());
    }

    DatosDeExencion aDatos() {
        return new DatosDeExencion(reason, fecha());
    }

    private @Nullable LocalDate fecha() {
        if (validUntil == null) {
            return null;
        }
        try {
            LocalDate fecha = LocalDate.parse(validUntil);
            if (fecha.getYear() >= 2000 && fecha.getYear() <= 2100) {
                return fecha;
            }
        } catch (DateTimeException e) {
            // cae al error de abajo
        }
        throw new InvalidExemptionException(
                "picoPlacaExemption.validUntil",
                "La fecha debe ser AAAA-MM-DD, existir y estar entre 2000 y 2100");
    }
}
