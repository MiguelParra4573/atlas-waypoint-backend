package com.promethea.atlas.waypoint.common;

import java.util.List;

public record PagedResult<T>(List<T> items, int page, int size, long total) {

    public PagedResult {
        items = List.copyOf(items);
    }
}
