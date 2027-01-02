package com.promethea.atlas.waypoint.delivery.domain;

import java.time.OffsetDateTime;

/** El tramo que llega a una parada desde la anterior, o desde el centro si es la primera. */
public record PlannedLeg(String polyline, OffsetDateTime plannedArrivalAt) {}
