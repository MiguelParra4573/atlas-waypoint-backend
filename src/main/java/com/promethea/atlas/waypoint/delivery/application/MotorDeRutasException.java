package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import java.util.List;

/**
 * El motor de rutas no pudo contestar. No es un error de negocio: {@link RutaService} lo absorbe.
 */
public class MotorDeRutasException extends RuntimeException {

    private final Motivo motivo;
    private final transient List<Integer> puntos;

    public MotorDeRutasException(Motivo motivo) {
        this(motivo, List.of());
    }

    /** {@code puntos}: posiciones, en la lista enviada al motor, de los puntos que fallan. */
    public MotorDeRutasException(Motivo motivo, List<Integer> puntos) {
        super(motivo.name());
        this.motivo = motivo;
        this.puntos = puntos;
    }

    public Motivo motivo() {
        return motivo;
    }

    public List<Integer> puntos() {
        return puntos;
    }
}
