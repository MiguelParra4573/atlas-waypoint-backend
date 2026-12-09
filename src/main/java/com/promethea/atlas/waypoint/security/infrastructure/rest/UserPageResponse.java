package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import java.util.List;

public record UserPageResponse(List<UserResponse> items, int page, int size, long total) {
    public static UserPageResponse desde(PagedResult<AppUser> resultado) {
        return new UserPageResponse(
                resultado.items().stream().map(UserResponse::desde).toList(),
                resultado.page(),
                resultado.size(),
                resultado.total());
    }
}
