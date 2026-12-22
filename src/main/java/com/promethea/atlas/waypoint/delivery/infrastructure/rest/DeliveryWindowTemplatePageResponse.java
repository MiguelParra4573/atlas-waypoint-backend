package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import java.util.List;

public record DeliveryWindowTemplatePageResponse(
        List<DeliveryWindowTemplateResponse> items, int page, int size, long total) {

    public static DeliveryWindowTemplatePageResponse desde(
            PagedResult<DeliveryWindowTemplate> result) {
        return new DeliveryWindowTemplatePageResponse(
                result.items().stream().map(DeliveryWindowTemplateResponse::desde).toList(),
                result.page(),
                result.size(),
                result.total());
    }
}
