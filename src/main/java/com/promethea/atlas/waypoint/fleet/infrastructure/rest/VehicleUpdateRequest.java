package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.Placa;
import com.promethea.atlas.waypoint.common.validacion.Placas;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.Locale;
import java.util.Optional;
import org.jspecify.annotations.Nullable;
import tools.jackson.databind.annotation.JsonDeserialize;

/**
 * Edición de vehículo. Una placa nula conserva la actual; una con valor la cambia. En {@code
 * picoPlacaExemption}, no enviar el campo conserva la exención, {@code null} la quita y un objeto
 * la reemplaza: por eso es un {@code Optional} que puede además ser nulo (campo ausente).
 */
@SuppressWarnings("NullableOptional") // nulo = campo ausente del JSON
public record VehicleUpdateRequest(
        @Nullable @Placa String plate,
        @NotBlank @Size(max = 20) String type,
        @Nullable @Positive @Max(100000) Integer capacityKg,
        @JsonDeserialize(using = ExemptionFieldDeserializer.class)
                @Nullable Optional<@Valid ExemptionDto> picoPlacaExemption) {

    public VehicleUpdateRequest(@Nullable String plate, String type, @Nullable Integer capacityKg) {
        this(plate, type, capacityKg, null);
    }

    public VehicleUpdateRequest {
        plate = Placas.normalizarONulo(plate);
        type = type == null ? null : type.strip().toUpperCase(Locale.ROOT);
    }
}
