package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Cuántos vehículos hay ahora dentro de cada geocerca. Cuenta a cualquiera que esté dentro, la
 * tenga asignada o no, con el mismo {@code Polygon.contiene} que usan las reglas. Las posiciones se
 * leen una vez para todas las geocercas.
 */
@Service
public class OcupacionDeGeocercas {

    private final PosicionesConSenal posiciones;
    private final PolygonFormat formato;

    public OcupacionDeGeocercas(PosicionesConSenal posiciones, PolygonFormat formato) {
        this.posiciones = posiciones;
        this.formato = formato;
    }

    /**
     * Por id de geocerca. Las desactivadas no salen: no cuentan como zona. Sin ninguna activa no se
     * consulta nada.
     */
    public Mono<Map<UUID, Integer>> contar(List<Geofence> geocercas) {
        List<Geofence> activas = geocercas.stream().filter(Geofence::active).toList();
        if (activas.isEmpty()) {
            return Mono.just(Map.of());
        }
        return posiciones
                .deLaFlota()
                .map(posicion -> new Vertex(posicion.lat(), posicion.lon()))
                .collectList()
                .map(
                        puntos ->
                                activas.stream()
                                        .collect(
                                                Collectors.toMap(
                                                        g -> Objects.requireNonNull(g.id()),
                                                        g -> dentro(g, puntos))));
    }

    private int dentro(Geofence geocerca, List<Vertex> puntos) {
        Polygon poligono = formato.leer(geocerca.polygon());
        return (int) puntos.stream().filter(poligono::contiene).count();
    }
}
