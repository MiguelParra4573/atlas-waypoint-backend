package com.promethea.atlas.waypoint.fleet.application;

import org.jspecify.annotations.Nullable;

/** Lo que una edición pide sobre la exención; sin este objeto, se conserva la actual. */
public record CambioDeExencion(@Nullable DatosDeExencion nueva) {}
