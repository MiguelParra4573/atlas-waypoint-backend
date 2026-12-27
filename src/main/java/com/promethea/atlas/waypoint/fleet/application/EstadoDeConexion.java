package com.promethea.atlas.waypoint.fleet.application;

import org.jspecify.annotations.Nullable;

/**
 * Lo último que se sabe de la conexión de un GPS. La señal y el rechazo van por separado: un envío
 * rechazado no borra la última señal buena.
 */
public record EstadoDeConexion(
        @Nullable SenalDeDispositivo senal, @Nullable RechazoDeDispositivo rechazo) {

    public static final EstadoDeConexion SIN_DATOS = new EstadoDeConexion(null, null);

    /** Se queda con la señal y el rechazo más recientes de los dos. */
    public EstadoDeConexion combinar(EstadoDeConexion otro) {
        return new EstadoDeConexion(
                masReciente(senal, otro.senal), masReciente(rechazo, otro.rechazo));
    }

    private static @Nullable SenalDeDispositivo masReciente(
            @Nullable SenalDeDispositivo a, @Nullable SenalDeDispositivo b) {
        if (a == null) {
            return b;
        }
        return b != null && b.recibida().isAfter(a.recibida()) ? b : a;
    }

    private static @Nullable RechazoDeDispositivo masReciente(
            @Nullable RechazoDeDispositivo a, @Nullable RechazoDeDispositivo b) {
        if (a == null) {
            return b;
        }
        return b != null && b.en().isAfter(a.en()) ? b : a;
    }
}
