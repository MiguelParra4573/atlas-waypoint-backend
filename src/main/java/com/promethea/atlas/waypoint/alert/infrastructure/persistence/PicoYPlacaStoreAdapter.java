package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static com.promethea.atlas.waypoint.alert.infrastructure.persistence.ReglaDeAlertaStoreAdapter.enlazar;

import com.promethea.atlas.waypoint.alert.application.PicoYPlacaStore;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.CalendarioPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.FranjaHoraria;
import io.r2dbc.spi.Readable;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link PicoYPlacaStore}: la fila {@code PICO_Y_PLACA} de {@code alert_rule_config} y
 * las tablas {@code pico_placa_*}, con SQL directo.
 */
@Component
public class PicoYPlacaStoreAdapter implements PicoYPlacaStore {

    private static final String REGLA = "type = 'PICO_Y_PLACA' AND de_fabrica";

    /** Todo en una sentencia: una sola foto de la base aunque alguien esté guardando. */
    private static final String LEER =
            "SELECT enabled, severity, geofence_id, updated_at, updated_by,"
                    + " ARRAY(SELECT to_char(start_time, 'HH24:MI') FROM pico_placa_time_range"
                    + " ORDER BY start_time) AS inicios,"
                    + " ARRAY(SELECT to_char(end_time, 'HH24:MI') FROM pico_placa_time_range"
                    + " ORDER BY start_time) AS fines,"
                    + " ARRAY(SELECT day_of_week::int FROM pico_placa_digit"
                    + " ORDER BY day_of_week, digit) AS dias,"
                    + " ARRAY(SELECT digit::int FROM pico_placa_digit"
                    + " ORDER BY day_of_week, digit) AS digitos,"
                    + " ARRAY(SELECT vehicle_type FROM pico_placa_excluded_type"
                    + " ORDER BY vehicle_type) AS excluidos"
                    + " FROM alert_rule_config WHERE "
                    + REGLA;

    private final DatabaseClient db;

    public PicoYPlacaStoreAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<ConfiguracionPicoYPlaca> leer() {
        return db.sql(LEER).map(PicoYPlacaStoreAdapter::aConfiguracion).one();
    }

    @Override
    @Transactional
    public Mono<Void> guardar(ConfiguracionPicoYPlaca configuracion) {
        // El UPDATE va primero: bloquea la fila y dos guardados a la vez no se mezclan.
        return actualizarRegla(configuracion)
                .then(borrar("pico_placa_time_range"))
                .then(borrar("pico_placa_digit"))
                .then(borrar("pico_placa_excluded_type"))
                .thenMany(insertarFranjas(configuracion.calendario()))
                .thenMany(insertarDigitos(configuracion.calendario()))
                .thenMany(insertarExcluidos(configuracion.tiposExcluidos()))
                .then();
    }

    private Mono<Void> actualizarRegla(ConfiguracionPicoYPlaca c) {
        var sentencia =
                db.sql(
                                "UPDATE alert_rule_config SET enabled = :enabled, severity ="
                                        + " :severity, geofence_id = :geocerca, updated_at ="
                                        + " :actualizada, updated_by = :autor WHERE "
                                        + REGLA)
                        .bind("enabled", c.enabled())
                        .bind("severity", c.severity().name());
        sentencia = enlazar(sentencia, "geocerca", c.geofenceId(), UUID.class);
        sentencia = enlazar(sentencia, "actualizada", c.updatedAt(), OffsetDateTime.class);
        return enlazar(sentencia, "autor", c.updatedBy(), UUID.class)
                .fetch()
                .rowsUpdated()
                .filter(filas -> filas == 1)
                .switchIfEmpty(
                        Mono.error(() -> new IllegalStateException("Falta la regla PICO_Y_PLACA")))
                .then();
    }

    private Mono<Void> borrar(String tabla) {
        return db.sql("DELETE FROM " + tabla).then();
    }

    private Flux<Void> insertarFranjas(CalendarioPicoYPlaca calendario) {
        return Flux.fromIterable(calendario.franjas())
                .concatMap(
                        f ->
                                db.sql(
                                                "INSERT INTO pico_placa_time_range (start_time,"
                                                        + " end_time) VALUES (:inicio, :fin)")
                                        .bind("inicio", f.inicio())
                                        .bind("fin", f.fin())
                                        .then());
    }

    private Flux<Void> insertarDigitos(CalendarioPicoYPlaca calendario) {
        return Flux.fromIterable(calendario.digitosPorDia().entrySet())
                .concatMap(
                        dia ->
                                Flux.fromIterable(dia.getValue())
                                        .concatMap(
                                                digito ->
                                                        db.sql(
                                                                        "INSERT INTO"
                                                                            + " pico_placa_digit"
                                                                            + " (day_of_week,"
                                                                            + " digit) VALUES"
                                                                            + " (:dia, :digito)")
                                                                .bind(
                                                                        "dia",
                                                                        dia.getKey().getValue())
                                                                .bind("digito", digito)
                                                                .then()));
    }

    private Flux<Void> insertarExcluidos(List<String> codigos) {
        return Flux.fromIterable(codigos)
                .concatMap(
                        codigo ->
                                db.sql(
                                                "INSERT INTO pico_placa_excluded_type"
                                                        + " (vehicle_type) VALUES (:codigo)")
                                        .bind("codigo", codigo)
                                        .then());
    }

    private static ConfiguracionPicoYPlaca aConfiguracion(Readable fila) {
        return new ConfiguracionPicoYPlaca(
                Boolean.TRUE.equals(fila.get("enabled", Boolean.class)),
                AlertSeverity.valueOf(fila.get("severity", String.class)),
                fila.get("geofence_id", UUID.class),
                new CalendarioPicoYPlaca(franjas(fila), digitos(fila)),
                List.of(Objects.requireNonNull(fila.get("excluidos", String[].class))),
                fila.get("updated_at", OffsetDateTime.class),
                fila.get("updated_by", UUID.class));
    }

    private static List<FranjaHoraria> franjas(Readable fila) {
        String[] inicios = Objects.requireNonNull(fila.get("inicios", String[].class));
        String[] fines = Objects.requireNonNull(fila.get("fines", String[].class));
        var franjas = new ArrayList<FranjaHoraria>();
        for (int i = 0; i < inicios.length; i++) {
            franjas.add(new FranjaHoraria(LocalTime.parse(inicios[i]), LocalTime.parse(fines[i])));
        }
        return franjas;
    }

    private static Map<DayOfWeek, Set<Integer>> digitos(Readable fila) {
        Integer[] dias = Objects.requireNonNull(fila.get("dias", Integer[].class));
        Integer[] digitos = Objects.requireNonNull(fila.get("digitos", Integer[].class));
        var porDia = new EnumMap<DayOfWeek, Set<Integer>>(DayOfWeek.class);
        for (int i = 0; i < dias.length; i++) {
            porDia.computeIfAbsent(DayOfWeek.of(dias[i]), dia -> new TreeSet<>()).add(digitos[i]);
        }
        return porDia;
    }
}
