package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.security.domain.Role;
import java.util.List;

public record RolePageResponse(List<RoleResponse> items, int page, int size, long total) {

    public static RolePageResponse desde(PagedResult<Role> resultado) {
        return new RolePageResponse(
                resultado.items().stream().map(RoleResponse::desde).toList(),
                resultado.page(),
                resultado.size(),
                resultado.total());
    }
}
