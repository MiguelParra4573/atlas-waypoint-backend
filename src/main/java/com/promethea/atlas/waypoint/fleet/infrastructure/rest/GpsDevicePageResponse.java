package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import java.util.List;

public record GpsDevicePageResponse(List<GpsDeviceResponse> items, int page, int size, long total) {

    public static GpsDevicePageResponse desde(PagedResult<GpsDevice> result) {
        return new GpsDevicePageResponse(
                result.items().stream().map(GpsDeviceResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
