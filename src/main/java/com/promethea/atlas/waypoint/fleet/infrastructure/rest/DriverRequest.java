package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.Cedula;
import com.promethea.atlas.waypoint.common.validacion.Cedulas;
import com.promethea.atlas.waypoint.common.validacion.NombrePersona;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.jspecify.annotations.Nullable;

/**
 * Alta o edición de conductor. El documento es una cédula ecuatoriana opcional: espacios y guiones
 * se quitan y un blanco equivale a no enviarlo.
 */
public record DriverRequest(
        @NotBlank @Size(max = 120) @NombrePersona String fullName,
        @Cedula @Nullable String document) {

    public DriverRequest {
        fullName = fullName == null ? null : fullName.strip();
        document = Cedulas.normalizarONulo(document);
    }
}
