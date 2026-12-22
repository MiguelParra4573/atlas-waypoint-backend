package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

public record DistributionCenterRequest(
        @NotBlank(message = "el nombre es obligatorio") @Size(max = 120, message = "el nombre admite hasta 120 caracteres") String name,
        @NotNull @DecimalMin(value = "-5.02", message = "la latitud debe estar dentro de Ecuador") @DecimalMax(value = "1.46", message = "la latitud debe estar dentro de Ecuador") BigDecimal lat,
        @NotNull @DecimalMin(value = "-81.1", message = "la longitud debe estar dentro de Ecuador") @DecimalMax(value = "-75.18", message = "la longitud debe estar dentro de Ecuador") BigDecimal lon,
        @Nullable @Size(max = 200, message = "la dirección admite hasta 200 caracteres") String address) {}
