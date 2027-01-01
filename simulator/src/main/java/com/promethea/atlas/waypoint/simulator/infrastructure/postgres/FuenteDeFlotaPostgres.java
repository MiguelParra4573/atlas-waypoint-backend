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
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.PermissionDeniedDataAccessException;
import org.springframework.jdbc.BadSqlGrammarException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;

/**
 * Los vehículos operativos ({@code IDLE} o {@code ACTIVE}) y las rutas activas con sus puntos en
 * orden de {@code seq}. Una ruta con menos de dos puntos se descarta, porque el vehículo se
 * quedaría quieto.
 *
 * <p>Las rutas se reparten por grupos de tres vehículos seguidos: los tres primeros por placa van a
 * la primera, los tres siguientes a la segunda, y al acabarse las rutas se vuelve a empezar. Así
 * las placas que comparten geocerca recorren rutas de la misma zona. La posición de cada uno cuenta
 * toda la flota, incluidos los que no están operativos: retirar un vehículo, o pedir menos, no
 * cambia la ruta de los demás.
 */
@Component
public class FuenteDeFlotaPostgres implements FuenteDeFlota {

    private static final String VEHICULOS =
            """
            SELECT id, posicion
            FROM (SELECT id, plate, status, row_number() OVER (ORDER BY plate) - 1 AS posicion
                  FROM vehicle) flota
            WHERE status IN ('IDLE', 'ACTIVE')
            ORDER BY plate
            LIMIT :cuantos
            """;

    private static final int VEHICULOS_POR_RUTA = 3;

    private static final String PUNTOS =
            """
            SELECT r.name, p.lat, p.lon
            FROM route r JOIN route_point p ON p.route_id = r.id
            WHERE r.active
            ORDER BY r.name, p.seq
            """;

    private static final String SEMAFOROS =
            """
            SELECT r.name, s.distance_m
            FROM route r JOIN route_traffic_light s ON s.route_id = r.id
            WHERE r.active
            ORDER BY r.name, s.distance_m
            """;

    private static final Logger LOG = LoggerFactory.getLogger(FuenteDeFlotaPostgres.class);

    private final JdbcClient jdbc;

    public FuenteDeFlotaPostgres(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<VehiculoEnRuta> cargar(int cuantos) {
        List<FilaDeVehiculo> vehiculos =
                jdbc.sql(VEHICULOS).param("cuantos", cuantos).query(FilaDeVehiculo.class).list();
        List<Ruta> rutas = rutas();
        if (vehiculos.isEmpty() || rutas.isEmpty()) {
            return List.of();
        }
        return vehiculos.stream()
                .map(
                        vehiculo ->
                                new VehiculoEnRuta(
                                        vehiculo.id(),
                                        rutas.get(
                                                vehiculo.posicion()
                                                        / VEHICULOS_POR_RUTA
                                                        % rutas.size())))
                .toList();
    }

    private List<Ruta> rutas() {
        Map<String, List<PuntoDeRuta>> puntosPorRuta = new LinkedHashMap<>();
        for (FilaDePunto fila : jdbc.sql(PUNTOS).query(FilaDePunto.class).list()) {
            puntosPorRuta
                    .computeIfAbsent(fila.name(), nombre -> new ArrayList<>())
                    .add(new PuntoDeRuta(fila.lat(), fila.lon()));
        }
        Map<String, List<Double>> semaforosPorRuta = semaforos();
        return puntosPorRuta.entrySet().stream()
                .filter(ruta -> ruta.getValue().size() >= 2)
                .map(
                        ruta ->
                                new Ruta(
                                        ruta.getKey(),
                                        ruta.getValue(),
                                        semaforosPorRuta.getOrDefault(ruta.getKey(), List.of())))
                .toList();
    }

    /**
     * Los semáforos son opcionales: sin la tabla o sin permiso sobre ella, los vehículos corren sin
     * parar en ellos. Se arregla repitiendo usuario-simulador.sql después de migrar el backend.
     */
    private Map<String, List<Double>> semaforos() {
        try {
            return jdbc.sql(SEMAFOROS).query(FilaDeSemaforo.class).list().stream()
                    .collect(
                            Collectors.groupingBy(
                                    FilaDeSemaforo::name,
                                    Collectors.mapping(
                                            FilaDeSemaforo::distanceM, Collectors.toList())));
        } catch (BadSqlGrammarException | PermissionDeniedDataAccessException e) {
            LOG.warn("Corrida sin semáforos: no se pudo leer route_traffic_light", e);
            return Map.of();
        }
    }

    /** Un vehículo operativo y su posición por placa dentro de toda la flota, desde cero. */
    record FilaDeVehiculo(UUID id, int posicion) {}

    /** Una fila de la consulta de semáforos. */
    record FilaDeSemaforo(String name, double distanceM) {}

    /** Una fila de la consulta de puntos, ya ordenada por ruta y por {@code seq}. */
    record FilaDePunto(String name, double lat, double lon) {}
}
