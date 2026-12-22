package com.promethea.atlas.waypoint.alert.application;

import org.jspecify.annotations.Nullable;

/** Lo que un ADMIN envía para una regla; la severidad llega como texto y se valida al guardar. */
public record CambioDeRegla(
        boolean enabled,
        @Nullable String severity,
        @Nullable Integer lecturasDeExceso,
        @Nullable Integer paradaMinimaS,
        @Nullable Integer limiteGlobalKmh,
        @Nullable Integer sinSenalS) {}
