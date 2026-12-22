package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.common.PagedResult;
import java.util.List;

/** Una página del panel de alertas. */
public record AlertPageResponse(List<AlertResponse> items, int page, int size, long total) {

    public static AlertPageResponse desde(PagedResult<Alert> resultado) {
        return new AlertPageResponse(
                resultado.items().stream().map(AlertResponse::desde).toList(),
                resultado.page(),
                resultado.size(),
                resultado.total());
    }
}
