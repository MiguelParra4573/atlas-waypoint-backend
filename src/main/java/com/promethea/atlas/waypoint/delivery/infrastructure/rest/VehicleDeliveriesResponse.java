package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.VehicleDeliveries;
import java.util.List;

public record VehicleDeliveriesResponse(
        List<DeliveryResponse> items, List<DeliveryResponse> active) {

    public static VehicleDeliveriesResponse desde(VehicleDeliveries resultado) {
        return new VehicleDeliveriesResponse(
                resultado.todas().stream().map(DeliveryResponse::desde).toList(),
                resultado.activas().stream().map(DeliveryResponse::desde).toList());
    }
}
