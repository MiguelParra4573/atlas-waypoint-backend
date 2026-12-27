package com.promethea.atlas.waypoint.alert.application;

import java.util.List;
import org.jspecify.annotations.Nullable;

/** Lo que un ADMIN envía para una regla propia; todo se valida al guardar. */
public record CambioDeReglaPropia(
        @Nullable String type,
        @Nullable String name,
        @Nullable List<@Nullable String> vehicleTypes,
        CambioDeRegla regla) {}
