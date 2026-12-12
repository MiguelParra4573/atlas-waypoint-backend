package com.promethea.atlas.waypoint.fleet.application;

import java.util.UUID;
import reactor.core.publisher.Mono;

public interface OngoingDeliveries {

    Mono<Boolean> tieneEntregasEnTransito(UUID vehicleId);
}
