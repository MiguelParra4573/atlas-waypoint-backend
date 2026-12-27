package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.BandejaDeAlertas;
import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import io.r2dbc.spi.Row;
import io.r2dbc.spi.RowMetadata;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.data.r2dbc.convert.R2dbcConverter;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link BandejaDeAlertas}: una sola consulta, así los totales, el orden y las alertas
 * salen de la misma foto de la base. Lee {@code vehicle}, {@code driver_assignment} y {@code
 * driver} con SQL, como {@link EntregasVigiladasAdapter}: filtrar, ordenar y paginar en la base
 * exige el cruce, y alert no puede importar el dominio de fleet.
 */
@Component
public class BandejaDeAlertasAdapter implements BandejaDeAlertas {

    // "totales" va a la izquierda para que sus cifras lleguen también con la página vacía.
    private static final String CONSULTA =
            """
            WITH filtradas AS (
                SELECT a.*, v.plate, v.status AS vehicle_status,
                    CASE a.severity WHEN 'HIGH' THEN 3 WHEN 'MEDIUM' THEN 2 ELSE 1 END AS peso
                FROM alert a
                JOIN vehicle v ON v.id = a.vehicle_id
                WHERE a.status <> 'RESOLVED' AND v.status <> 'DECOMMISSIONED'
                    AND (CAST(:type AS varchar) IS NULL OR a.type = :type)
                    AND (CAST(:severity AS varchar) IS NULL OR a.severity = :severity)
                    AND (CAST(:status AS varchar) IS NULL OR a.status = :status)
                    AND (CAST(:placa AS varchar) IS NULL OR strpos(v.plate, :placa) > 0)
            ),
            grupos AS (
                SELECT vehicle_id, max(peso) AS gravedad, max(triggered_at) AS ultima,
                    count(*) AS abiertas,
                    count(*) FILTER (WHERE status = 'ACTIVE') AS sin_reconocer
                FROM filtradas
                GROUP BY vehicle_id
            ),
            totales AS (
                SELECT count(*) AS vehiculos,
                    CAST(coalesce(sum(abiertas), 0) AS bigint) AS abiertas,
                    CAST(coalesce(sum(sin_reconocer), 0) AS bigint) AS sin_reconocer
                FROM grupos
            ),
            pagina AS (
                SELECT vehicle_id, gravedad, ultima FROM grupos
                ORDER BY gravedad DESC, ultima DESC, vehicle_id
                LIMIT :size OFFSET :offset
            )
            SELECT t.vehiculos AS total_vehiculos, t.abiertas AS total_abiertas,
                t.sin_reconocer AS total_sin_reconocer, d.full_name AS driver_name, f.*
            FROM totales t
            LEFT JOIN pagina p ON true
            LEFT JOIN filtradas f ON f.vehicle_id = p.vehicle_id
            LEFT JOIN driver_assignment da
                ON da.vehicle_id = p.vehicle_id AND da.ended_at IS NULL
            LEFT JOIN driver d ON d.id = da.driver_id
            ORDER BY p.gravedad DESC, p.ultima DESC, p.vehicle_id,
                f.peso DESC, f.triggered_at DESC, f.id
            """;

    private final DatabaseClient db;
    private final R2dbcConverter converter;

    public BandejaDeAlertasAdapter(DatabaseClient db, R2dbcConverter converter) {
        this.db = db;
        this.converter = converter;
    }

    /** Una fila de la consulta; {@code alerta} es nula si la página no tiene vehículos. */
    private record Fila(
            long vehiculos,
            long abiertas,
            long sinReconocer,
            @Nullable Alert alerta,
            @Nullable String plate,
            @Nullable String vehicleStatus,
            @Nullable String driverName) {}

    @Override
    public Mono<Contenido> consultar(Filtro filtro, PageParams pagina) {
        DatabaseClient.GenericExecuteSpec sql =
                db.sql(CONSULTA)
                        .bind("size", pagina.size())
                        .bind("offset", pagina.desplazamiento());
        sql = opcional(sql, "type", filtro.type() == null ? null : filtro.type().name());
        sql =
                opcional(
                        sql,
                        "severity",
                        filtro.severity() == null ? null : filtro.severity().name());
        sql = opcional(sql, "status", filtro.status() == null ? null : filtro.status().name());
        sql = opcional(sql, "placa", filtro.placa());
        return sql.map(this::leer).all().collectList().map(filas -> armar(filas, pagina));
    }

    private static DatabaseClient.GenericExecuteSpec opcional(
            DatabaseClient.GenericExecuteSpec sql, String nombre, @Nullable String valor) {
        return valor == null ? sql.bindNull(nombre, String.class) : sql.bind(nombre, valor);
    }

    private Fila leer(Row fila, RowMetadata metadatos) {
        boolean conAlerta = fila.get("id", UUID.class) != null;
        return new Fila(
                Objects.requireNonNull(fila.get("total_vehiculos", Long.class)),
                Objects.requireNonNull(fila.get("total_abiertas", Long.class)),
                Objects.requireNonNull(fila.get("total_sin_reconocer", Long.class)),
                conAlerta ? converter.read(Alert.class, fila, metadatos) : null,
                fila.get("plate", String.class),
                fila.get("vehicle_status", String.class),
                fila.get("driver_name", String.class));
    }

    /** Las filas llegan ordenadas; agrupar por vehículo conservando el orden arma la página. */
    private static Contenido armar(List<Fila> filas, PageParams pagina) {
        Fila totales = filas.getFirst();
        Map<UUID, List<Fila>> porVehiculo =
                filas.stream()
                        .filter(f -> f.alerta() != null)
                        .collect(
                                Collectors.groupingBy(
                                        f -> Objects.requireNonNull(f.alerta()).vehicleId(),
                                        LinkedHashMap::new,
                                        Collectors.toList()));
        List<Vehiculo> vehiculos =
                porVehiculo.values().stream().map(BandejaDeAlertasAdapter::vehiculo).toList();
        return new Contenido(
                new PagedResult<>(vehiculos, pagina.page(), pagina.size(), totales.vehiculos()),
                totales.abiertas(),
                totales.sinReconocer());
    }

    private static Vehiculo vehiculo(List<Fila> filas) {
        Fila primera = filas.getFirst();
        List<Alert> alertas = filas.stream().map(f -> Objects.requireNonNull(f.alerta())).toList();
        return new Vehiculo(
                alertas.getFirst().vehicleId(),
                Objects.requireNonNull(primera.plate()),
                Objects.requireNonNull(primera.vehicleStatus()),
                primera.driverName(),
                alertas);
    }
}
