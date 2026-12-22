package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

public record DeliveryWindowTemplateResponse(
        UUID id, String name, String startTime, String endTime, boolean active) {

    private static final DateTimeFormatter HORA = DateTimeFormatter.ofPattern("HH:mm");

    public static DeliveryWindowTemplateResponse desde(DeliveryWindowTemplate plantilla) {
        return new DeliveryWindowTemplateResponse(
                Objects.requireNonNull(plantilla.id()),
                plantilla.name(),
                HORA.format(plantilla.startTime()),
                HORA.format(plantilla.endTime()),
                plantilla.active());
    }
}
