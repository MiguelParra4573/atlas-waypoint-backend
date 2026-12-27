package com.promethea.atlas.waypoint.alert.application;

import java.time.OffsetDateTime;
import java.util.UUID;
import reactor.core.publisher.Flux;

/** Puerto de salida: cuándo llegó la última posición de cada vehículo operativo. */
public interface UltimasSenales {

    /**
     * Un elemento por vehículo operativo que alguna vez publicó; sin posición no hay señal que
     * perder.
     */
    Flux<UltimaSenal> deVehiculosOperativos();

    /** La hora y el lugar de la última posición conocida de un vehículo. */
    record UltimaSenal(UUID vehicleId, OffsetDateTime ts, double lat, double lon) {}
}
