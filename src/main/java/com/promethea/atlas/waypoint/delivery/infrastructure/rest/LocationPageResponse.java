package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import java.util.List;

public record LocationPageResponse(List<LocationResponse> items, int page, int size, long total) {
    public static LocationPageResponse desde(PagedResult<Location> result) {
        return new LocationPageResponse(
                result.items().stream().map(LocationResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
