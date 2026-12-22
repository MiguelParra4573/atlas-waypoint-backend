package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.jspecify.annotations.Nullable;

public record LocationRequest(
        @NotBlank @Size(max = 120) String name,
        @NotNull @DecimalMin(value = "-5.02", message = "la latitud debe estar dentro de Ecuador") @DecimalMax(value = "1.46", message = "la latitud debe estar dentro de Ecuador") BigDecimal lat,
        @NotNull @DecimalMin(value = "-81.1", message = "la longitud debe estar dentro de Ecuador") @DecimalMax(value = "-75.18", message = "la longitud debe estar dentro de Ecuador") BigDecimal lon,
        @Nullable @Min(value = 10, message = "el radio debe estar entre 10 y 5000 m") @Max(value = 5000, message = "el radio debe estar entre 10 y 5000 m") Integer radiusM) {}
