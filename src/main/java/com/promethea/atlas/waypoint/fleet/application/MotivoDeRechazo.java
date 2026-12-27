package com.promethea.atlas.waypoint.fleet.application;

/** Por qué no se aceptó lo que mandó un GPS registrado. */
public enum MotivoDeRechazo {
    SIN_VEHICULO,
    TOKEN_INVALIDO,
    LECTURA_INVALIDA,
    DEMASIADAS_LECTURAS,
    DISPOSITIVO_DE_BAJA
}
