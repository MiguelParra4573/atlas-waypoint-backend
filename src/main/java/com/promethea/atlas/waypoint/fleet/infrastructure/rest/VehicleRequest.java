package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.Placa;
import com.promethea.atlas.waypoint.common.validacion.Placas;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import org.jspecify.annotations.Nullable;

/** Alta de vehículo. La placa se normaliza (recorte y mayúsculas) antes de validarse. */
public record VehicleRequest(
        @NotBlank @Placa String plate,
        @NotBlank @Size(max = 20) String type,
        @Nullable @Positive @Max(100000) Integer capacityKg,
        @Nullable @Valid ExemptionDto picoPlacaExemption) {

    public VehicleRequest(String plate, String type, @Nullable Integer capacityKg) {
        this(plate, type, capacityKg, null);
    }

    public VehicleRequest {
        plate = Placas.normalizarONulo(plate);
        type = type == null ? null : type.strip().toUpperCase(Locale.ROOT);
    }
}
