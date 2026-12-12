package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import java.util.List;

public record DeliveryPageResponse(List<DeliveryResponse> items, int page, int size, long total) {

    public static DeliveryPageResponse desde(PagedResult<Delivery> results) {
        return new DeliveryPageResponse(
                results.items().stream().map(DeliveryResponse::desde).toList(),
                results.page(),
                results.size(),
                results.total());
    }
}
