package com.promethea.atlas.waypoint.delivery.application;

import java.util.UUID;

/** Un paquete que no está en ninguna ruta y habría que volver a programar. */
public record PaqueteSinProgramar(UUID deliveryId, String code, String recipient, Motivo reason) {

    public enum Motivo {
        /** Quedó sin ruta antes de salir. */
        FREE,
        /** Su último intento no se entregó. */
        NOT_DELIVERED
    }
}
