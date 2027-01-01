package com.promethea.atlas.waypoint.security.application;

import com.promethea.atlas.waypoint.common.ServicioNoDisponibleException;

/** No hay servidor de correo configurado. */
public class RecoveryUnavailableException extends ServicioNoDisponibleException {

    public RecoveryUnavailableException() {
        super(
                "La recuperación por correo no está disponible. Pide a un administrador que"
                        + " restablezca tu contraseña.");
    }
}
