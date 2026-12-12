package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.util.List;

public record VehicleDeliveries(List<Delivery> todas, List<Delivery> activas) {}
