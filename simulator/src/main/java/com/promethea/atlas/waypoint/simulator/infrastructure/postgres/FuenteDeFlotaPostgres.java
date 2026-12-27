package com.promethea.atlas.waypoint.simulator.infrastructure.postgres;

import com.promethea.atlas.waypoint.simulator.application.FuenteDeFlota;
import com.promethea.atlas.waypoint.simulator.application.VehiculoEnRuta;
import com.promethea.atlas.waypoint.simulator.domain.PuntoDeRuta;
import com.promethea.atlas.waypoint.simulator.domain.Ruta;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.IntStream;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Los vehículos operativos ({@code IDLE} o {@code ACTIVE}) y las rutas activas con sus puntos en
 * orden de {@code seq}. Una ruta con menos de dos puntos se descarta, porque el vehículo se
 * quedaría quieto.
 *
 * <p>Las rutas se reparten por grupos de vehículos seguidos: con 100 operativos y 30 rutas, los
 * tres primeros por placa van a la primera, los tres siguientes a la segunda, y al acabarse las
 * rutas se vuelve a empezar. Así las placas que comparten geocerca recorren rutas de la misma zona.
 * El tamaño del grupo sale de toda la flota operativa y no de cuántos se piden, para que un
 * vehículo tenga siempre la misma ruta aunque la corrida sea más corta.
 */
@Component
public class FuenteDeFlotaPostgres implements FuenteDeFlota {

    private static final String VEHICULOS =
            """
            SELECT id FROM vehicle
            WHERE status IN ('IDLE', 'ACTIVE')
            ORDER BY plate
            LIMIT :cuantos
            """;

    private static final String OPERATIVOS =
            "SELECT count(*) FROM vehicle WHERE status IN ('IDLE', 'ACTIVE')";

    private static final String PUNTOS =
            """
            SELECT r.name, p.lat, p.lon
            FROM route r JOIN route_point p ON p.route_id = r.id
            WHERE r.active
            ORDER BY r.name, p.seq
            """;

    private final JdbcClient jdbc;

    public FuenteDeFlotaPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VehiculoEnRuta> cargar(int cuantos) {
        List<UUID> vehiculos =
                jdbc.sql(VEHICULOS).param("cuantos", cuantos).query(UUID.class).list();
        List<Ruta> rutas = rutas();
        if (vehiculos.isEmpty() || rutas.isEmpty()) {
            return List.of();
        }
        int operativos = jdbc.sql(OPERATIVOS).query(Integer.class).single();
        int porRuta = Math.max(1, operativos / rutas.size());
        return IntStream.range(0, vehiculos.size())
                .mapToObj(
                        i ->
                                new VehiculoEnRuta(
                                        vehiculos.get(i), rutas.get(i / porRuta % rutas.size())))
                .toList();
    }

    private List<Ruta> rutas() {
        Map<String, List<PuntoDeRuta>> puntosPorRuta = new LinkedHashMap<>();
        for (FilaDePunto fila : jdbc.sql(PUNTOS).query(FilaDePunto.class).list()) {
            puntosPorRuta
                    .computeIfAbsent(fila.name(), nombre -> new ArrayList<>())
                    .add(new PuntoDeRuta(fila.lat(), fila.lon()));
        }
        return puntosPorRuta.entrySet().stream()
                .filter(ruta -> ruta.getValue().size() >= 2)
                .map(ruta -> new Ruta(ruta.getKey(), ruta.getValue()))
                .toList();
    }

    /** Una fila de la consulta de puntos, ya ordenada por ruta y por {@code seq}. */
    record FilaDePunto(String name, double lat, double lon) {}
}
