package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.GuiaDeConexion;
import java.util.List;

/** Lo que el instalador copia en el celular o en el equipo. No lleva secretos ni tokens. */
public record GuiaDeConexionResponse(String phoneUrlBase, Gateway gateway) {

    public record Gateway(String host, boolean enabled, List<Brand> brands) {}

    public record Brand(String code, String name, String protocol, int port) {}

    static GuiaDeConexionResponse desde(GuiaDeConexion.Guia guia) {
        return new GuiaDeConexionResponse(
                guia.phoneUrlBase(),
                new Gateway(
                        guia.gatewayHost(),
                        guia.habilitada(),
                        guia.marcas().stream()
                                .map(
                                        m ->
                                                new Brand(
                                                        m.codigo(),
                                                        m.nombre(),
                                                        m.protocolo(),
                                                        m.puerto()))
                                .toList()));
    }
}
