package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import org.springframework.stereotype.Service;

/** Arma la guía para conectar un celular o un GPS físico a partir de la configuración. */
@Service
public class GuiaDeConexion {

    /** Una marca con el puerto abierto. */
    public record MarcaAbierta(String codigo, String nombre, String protocolo, int puerto) {}

    /**
     * Lo que la guía cuenta.
     *
     * @param habilitada falso si falta el servidor público o el secreto de la pasarela
     */
    public record Guia(
            String phoneUrlBase,
            String gatewayHost,
            boolean habilitada,
            List<MarcaAbierta> marcas) {}

    private final Guia guia;

    public GuiaDeConexion(GpsProperties gps, IngestaHttpProperties ingesta) {
        List<MarcaAbierta> abiertas =
                gps.marcasAbiertas().stream()
                        .distinct()
                        .map(codigo -> abierta(codigo, gps))
                        .toList();
        this.guia =
                new Guia(
                        gps.phoneUrlBase(),
                        gps.gatewayHost(),
                        !gps.gatewayHost().isEmpty() && !ingesta.traccarSecreto().isBlank(),
                        abiertas);
    }

    private static MarcaAbierta abierta(String codigo, GpsProperties gps) {
        var marca = java.util.Objects.requireNonNull(gps.marcas().get(codigo));
        return new MarcaAbierta(codigo, marca.nombre(), marca.protocolo(), marca.puerto());
    }

    public Guia actual() {
        return guia;
    }
}
