package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import java.util.List;

public record VehicleTypePageResponse(
        List<VehicleTypeResponse> items, int page, int size, long total) {

    public static VehicleTypePageResponse desde(PagedResult<VehicleType> result) {
        return new VehicleTypePageResponse(
                result.items().stream().map(VehicleTypeResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
