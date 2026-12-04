package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.List;

public record VehiclePageResponse(List<VehicleResponse> items, int page, int size, long total) {

    public static VehiclePageResponse desde(PagedResult<Vehicle> result) {
        return new VehiclePageResponse(
                result.items().stream().map(VehicleResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
