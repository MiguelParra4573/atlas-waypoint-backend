package com.promethea.atlas.waypoint.alert.domain;

/** Los tipos de alerta, uno por regla. */
public enum AlertType {

    /** Velocidad sobre el límite en N lecturas consecutivas. */
    SPEEDING,

    /** Punto fuera del polígono asignado al vehículo. */
    GEOFENCE_EXIT,

    /** Casi detenido más de X minutos y fuera del radio de un punto de entrega. */
    LONG_STOP,

    /** Expiró el TTL de la última posición en Redis. */
    NO_SIGNAL,

    /** Venció la ventana planificada y la entrega no está entregada. */
    DELIVERY_DELAYED,

    /** Circula dentro de la zona en un día y franja en que su placa tiene restricción. */
    PICO_Y_PLACA
}
