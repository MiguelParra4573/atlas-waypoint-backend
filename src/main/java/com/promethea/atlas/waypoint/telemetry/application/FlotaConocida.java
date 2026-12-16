package com.promethea.atlas.waypoint.telemetry.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

public interface FlotaConocida {

    Mono<Boolean> existe(UUID vehicleId);
}
