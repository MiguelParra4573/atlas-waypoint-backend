package com.promethea.atlas.waypoint.fleet.domain;

/**
 * Para qué sirve una geocerca. Solo describe: no cambia qué se evalúa ni crea alertas. Los mismos
 * valores que el CHECK {@code ck_geofence_purpose}.
 */
public enum GeofencePurpose {
    DELIVERY,
    SLOW_ZONE,
    RISK,
    DEPOT,
    OTHER
}
