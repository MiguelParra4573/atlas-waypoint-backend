package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import java.util.UUID;

/** Cuerpo de {@code POST /alerts/acknowledge}; los ids repetidos cuentan una vez. */
public record ReconocerAlertasRequest(
        @NotNull(message = "Indica las alertas") @Size(min = 1, max = 200, message = "Envía entre 1 y 200 alertas") List<@NotNull(message = "No puede haber ids vacíos") UUID> ids) {}
