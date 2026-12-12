package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.PolygonFormat;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.List;
import org.springframework.stereotype.Component;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

@Component
public class JacksonPolygonFormat implements PolygonFormat {

    private final JsonMapper json;

    public JacksonPolygonFormat(JsonMapper json) {
        this.json = json;
    }

    @Override
    public String escribir(Polygon polygon) {
        return json.writeValueAsString(polygon.vertices());
    }

    @Override
    public Polygon leer(String texto) {
        List<Vertex> vertices = json.readValue(texto, new TypeReference<List<Vertex>>() {});
        return new Polygon(vertices);
    }
}
