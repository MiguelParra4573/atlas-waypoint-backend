package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static com.promethea.atlas.waypoint.alert.infrastructure.persistence.ReglaDeAlertaStoreAdapter.enlazar;

import com.promethea.atlas.waypoint.alert.application.ReglaPropiaStore;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Horario;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaDuplicadaException;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link ReglaPropiaStore}, con SQL directo. La regla y sus tipos de vehículo se
 * escriben en una transacción; la clave de {@code alert_rule_vehicle_type} impide repetir condición
 * y tipo aunque dos peticiones lleguen a la vez.
 */
@Component
public class ReglaPropiaStoreAdapter implements ReglaPropiaStore {

    private final DatabaseClient db;

    public ReglaPropiaStoreAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<AlertType> condicionDe(UUID id) {
        return db.sql("SELECT type FROM alert_rule_config WHERE id = :id AND NOT de_fabrica")
                .bind("id", id)
                .map(fila -> AlertType.valueOf(fila.get("type", String.class)))
                .one();
    }

    @Override
    public Mono<UUID> geocercaDe(UUID id) {
        return db.sql(
                        "SELECT geofence_id FROM alert_rule_config WHERE id = :id AND NOT"
                                + " de_fabrica AND geofence_id IS NOT NULL")
                .bind("id", id)
                .map(fila -> Objects.requireNonNull(fila.get("geofence_id", UUID.class)))
                .one();
    }

    @Override
    @Transactional
    public Mono<Void> crear(ReglaDeAlerta regla) {
        return conValores(
                        db.sql(
                                "INSERT INTO alert_rule_config (id, type, name, de_fabrica,"
                                        + " enabled, severity, lecturas_de_exceso,"
                                        + " parada_minima_s, limite_global_kmh, sin_senal_s,"
                                        + " updated_at, updated_by, geofence_id, horario_dias,"
                                        + " horario_inicio, horario_fin) VALUES (:id, :type,"
                                        + " :name, false, :enabled, :severity, :lecturas, :parada,"
                                        + " :limite, :sinSenal, :actualizada, :autor, :geocerca,"
                                        + " :dias, :inicio, :fin)"),
                        regla)
                .bind("type", regla.type().name())
                .then()
                .then(insertarTipos(regla));
    }

    @Override
    @Transactional
    public Mono<Boolean> actualizar(ReglaDeAlerta regla) {
        UUID id = Objects.requireNonNull(regla.id());
        // El UPDATE va primero: bloquea la fila y dos ediciones de la misma regla no se mezclan.
        return conValores(
                        db.sql(
                                "UPDATE alert_rule_config SET name = :name, enabled = :enabled,"
                                        + " severity = :severity, lecturas_de_exceso = :lecturas,"
                                        + " parada_minima_s = :parada, limite_global_kmh ="
                                        + " :limite, sin_senal_s = :sinSenal, updated_at ="
                                        + " :actualizada, updated_by = :autor, geofence_id ="
                                        + " :geocerca, horario_dias = :dias, horario_inicio ="
                                        + " :inicio, horario_fin = :fin WHERE id = :id AND NOT"
                                        + " de_fabrica"),
                        regla)
                .fetch()
                .rowsUpdated()
                .flatMap(
                        filas ->
                                filas == 0
                                        ? Mono.just(false)
                                        : db.sql(
                                                        "DELETE FROM alert_rule_vehicle_type"
                                                                + " WHERE rule_id = :id")
                                                .bind("id", id)
                                                .then()
                                                .then(insertarTipos(regla))
                                                .thenReturn(true));
    }

    @Override
    public Mono<Boolean> borrar(UUID id) {
        return db.sql("DELETE FROM alert_rule_config WHERE id = :id AND NOT de_fabrica")
                .bind("id", id)
                .fetch()
                .rowsUpdated()
                .map(filas -> filas > 0);
    }

    private static DatabaseClient.GenericExecuteSpec conValores(
            DatabaseClient.GenericExecuteSpec sentencia, ReglaDeAlerta regla) {
        var conFijos =
                sentencia
                        .bind("id", Objects.requireNonNull(regla.id()))
                        .bind("name", Objects.requireNonNull(regla.name()))
                        .bind("enabled", regla.enabled())
                        .bind("severity", regla.severity().name());
        conFijos = enlazar(conFijos, "lecturas", regla.lecturasDeExceso(), Integer.class);
        conFijos = enlazar(conFijos, "parada", regla.paradaMinimaS(), Integer.class);
        conFijos = enlazar(conFijos, "limite", regla.limiteGlobalKmh(), Integer.class);
        conFijos = enlazar(conFijos, "sinSenal", regla.sinSenalS(), Integer.class);
        conFijos = enlazar(conFijos, "actualizada", regla.updatedAt(), OffsetDateTime.class);
        conFijos = enlazar(conFijos, "geocerca", regla.geofenceId(), UUID.class);
        Horario horario = regla.horario();
        conFijos =
                enlazar(
                        conFijos,
                        "dias",
                        horario == null
                                ? null
                                : horario.dias().stream()
                                        .map(d -> (short) d.getValue())
                                        .toArray(Short[]::new),
                        Short[].class);
        conFijos =
                enlazar(
                        conFijos,
                        "inicio",
                        horario == null ? null : horario.inicio(),
                        LocalTime.class);
        conFijos =
                enlazar(conFijos, "fin", horario == null ? null : horario.fin(), LocalTime.class);
        return enlazar(conFijos, "autor", regla.updatedBy(), UUID.class);
    }

    private Mono<Void> insertarTipos(ReglaDeAlerta regla) {
        return Flux.fromIterable(regla.vehicleTypes())
                .concatMap(
                        codigo ->
                                db.sql(
                                                "INSERT INTO alert_rule_vehicle_type (type,"
                                                        + " vehicle_type, rule_id) VALUES (:type,"
                                                        + " :tipoVehiculo, :id)")
                                        .bind("type", regla.type().name())
                                        .bind("tipoVehiculo", codigo)
                                        .bind("id", Objects.requireNonNull(regla.id()))
                                        .then())
                .then()
                .onErrorMap(
                        DuplicateKeyException.class,
                        e ->
                                new ReglaDeAlertaDuplicadaException(
                                        regla.type(), regla.vehicleTypes()));
    }
}
