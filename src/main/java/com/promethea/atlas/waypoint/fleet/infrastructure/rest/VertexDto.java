package com.promethea.atlas.waypoint.fleet.infrastructure.rest;

import com.promethea.atlas.waypoint.common.validacion.CoordenadaEcuador;
import com.promethea.atlas.waypoint.common.validacion.CoordenadaEcuador.Eje;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;

public record VertexDto(
        @CoordenadaEcuador(eje = Eje.LATITUD) double lat,
        @CoordenadaEcuador(eje = Eje.LONGITUD) double lon) {

    public static VertexDto desde(Vertex vertice) {
        return new VertexDto(vertice.lat(), vertice.lon());
    }
}
