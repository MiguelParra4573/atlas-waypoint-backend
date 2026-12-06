package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import java.time.OffsetDateTime;
import org.jspecify.annotations.Nullable;

public record ReleaseRequest(@Nullable OffsetDateTime endedAt) {}
