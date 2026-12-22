package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import java.util.List;

public record DistributionCenterPageResponse(
        List<DistributionCenterResponse> items, int page, int size, long total) {

    public static DistributionCenterPageResponse desde(PagedResult<DistributionCenter> result) {
        return new DistributionCenterPageResponse(
                result.items().stream().map(DistributionCenterResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
