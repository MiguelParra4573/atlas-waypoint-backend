package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/** Las horas llegan como texto {@code HH:mm} para validar el formato y devolver 422 por campo. */
public record DeliveryWindowTemplateRequest(
        @NotBlank(message = "el nombre es obligatorio") @Size(max = 120, message = "el nombre admite hasta 120 caracteres") String name,
        @NotBlank(message = "la hora de inicio es obligatoria") @Pattern(
                        regexp = DeliveryWindowTemplateRequest.HORA,
                        message = "la hora de inicio debe tener formato HH:mm")
                String startTime,
        @NotBlank(message = "la hora de fin es obligatoria") @Pattern(
                        regexp = DeliveryWindowTemplateRequest.HORA,
                        message = "la hora de fin debe tener formato HH:mm")
                String endTime) {

    static final String HORA = "^([01]\\d|2[0-3]):[0-5]\\d$";
}
