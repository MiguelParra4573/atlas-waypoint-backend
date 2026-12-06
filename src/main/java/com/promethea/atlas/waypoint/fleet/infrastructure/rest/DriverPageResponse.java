package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import java.util.List;

public record DriverPageResponse(List<DriverResponse> items, int page, int size, long total) {
    public static DriverPageResponse desde(PagedResult<Driver> result) {
        return new DriverPageResponse(
                result.items().stream().map(DriverResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
