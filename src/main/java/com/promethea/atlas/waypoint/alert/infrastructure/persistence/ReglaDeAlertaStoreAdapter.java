package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.ReglaDeAlertaStore;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Horario;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import io.r2dbc.spi.Readable;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Adaptador de {@link ReglaDeAlertaStore} sobre {@code alert_rule_config}, con SQL directo. */
@Component
public class ReglaDeAlertaStoreAdapter implements ReglaDeAlertaStore {

    private static final String COLUMNAS =
            "type, enabled, severity, lecturas_de_exceso, parada_minima_s, limite_global_kmh,"
                    + " sin_senal_s, updated_at, updated_by, id, name, ARRAY(SELECT"
                    + " v.vehicle_type FROM alert_rule_vehicle_type v WHERE v.rule_id ="
                    + " alert_rule_config.id ORDER BY v.vehicle_type) AS vehicle_types,"
                    + " geofence_id, horario_dias, horario_inicio, horario_fin";

    private final DatabaseClient db;

    public ReglaDeAlertaStoreAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Flux<ReglaDeAlerta> listar() {
        return db.sql("SELECT " + COLUMNAS + " FROM alert_rule_config ORDER BY name, type")
                .map(ReglaDeAlertaStoreAdapter::aRegla)
                .all();
    }

    @Override
    public Mono<ReglaDeAlerta> guardar(ReglaDeAlerta regla) {
        var sentencia =
                db.sql(
                                "UPDATE alert_rule_config SET enabled = :enabled, severity ="
                                        + " :severity, lecturas_de_exceso = :lecturas,"
                                        + " parada_minima_s = :parada, limite_global_kmh ="
                                        + " :limite, sin_senal_s = :sinSenal, updated_at ="
                                        + " :actualizada, updated_by = :autor WHERE type = :type"
                                        + " AND de_fabrica RETURNING "
                                        + COLUMNAS)
                        .bind("enabled", regla.enabled())
                        .bind("severity", regla.severity().name())
                        .bind("type", regla.type().name());
        sentencia = enlazar(sentencia, "lecturas", regla.lecturasDeExceso(), Integer.class);
        sentencia = enlazar(sentencia, "parada", regla.paradaMinimaS(), Integer.class);
        sentencia = enlazar(sentencia, "limite", regla.limiteGlobalKmh(), Integer.class);
        sentencia = enlazar(sentencia, "sinSenal", regla.sinSenalS(), Integer.class);
        sentencia = enlazar(sentencia, "actualizada", regla.updatedAt(), OffsetDateTime.class);
        sentencia = enlazar(sentencia, "autor", regla.updatedBy(), UUID.class);
        return sentencia.map(ReglaDeAlertaStoreAdapter::aRegla).one();
    }

    static <T> DatabaseClient.GenericExecuteSpec enlazar(
            DatabaseClient.GenericExecuteSpec sentencia,
            String nombre,
            @Nullable T valor,
            Class<T> tipo) {
        return valor == null ? sentencia.bindNull(nombre, tipo) : sentencia.bind(nombre, valor);
    }

    private static ReglaDeAlerta aRegla(Readable fila) {
        AlertType tipo = AlertType.valueOf(fila.get("type", String.class));
        return new ReglaDeAlerta(
                tipo,
                Boolean.TRUE.equals(fila.get("enabled", Boolean.class)),
                AlertSeverity.valueOf(fila.get("severity", String.class)),
                fila.get("lecturas_de_exceso", Integer.class),
                fila.get("parada_minima_s", Integer.class),
                fila.get("limite_global_kmh", Integer.class),
                fila.get("sin_senal_s", Integer.class),
                fila.get("updated_at", OffsetDateTime.class),
                fila.get("updated_by", UUID.class),
                fila.get("id", UUID.class),
                fila.get("name", String.class),
                List.of(Objects.requireNonNull(fila.get("vehicle_types", String[].class))),
                // La zona de pico y placa se lee y se edita por su propia configuración.
                tipo == AlertType.ZONE_ENTRY ? fila.get("geofence_id", UUID.class) : null,
                horarioDe(fila));
    }

    private static @Nullable Horario horarioDe(Readable fila) {
        Short[] dias = fila.get("horario_dias", Short[].class);
        LocalTime inicio = fila.get("horario_inicio", LocalTime.class);
        LocalTime fin = fila.get("horario_fin", LocalTime.class);
        if (dias == null || inicio == null || fin == null) {
            return null;
        }
        return new Horario(
                Arrays.stream(dias).map(d -> DayOfWeek.of(d)).collect(Collectors.toSet()),
                inicio,
                fin);
    }
}
