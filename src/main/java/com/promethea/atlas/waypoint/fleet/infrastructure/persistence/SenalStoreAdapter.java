package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.fleet.application.EstadoDeConexion;
import com.promethea.atlas.waypoint.fleet.application.FuenteDeSenal;
import com.promethea.atlas.waypoint.fleet.application.LecturaAceptada;
import com.promethea.atlas.waypoint.fleet.application.MotivoDeRechazo;
import com.promethea.atlas.waypoint.fleet.application.RechazoDeDispositivo;
import com.promethea.atlas.waypoint.fleet.application.SenalDeDispositivo;
import com.promethea.atlas.waypoint.fleet.application.SenalStore;
import io.r2dbc.spi.Readable;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.Map;
import java.util.Objects;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Tabla {@code gps_device_signal}, aparte de {@code gps_device} para no tocar su {@code updated_at}
 * ni su auditoría. La clave es el IMEI: la señal es del equipo físico.
 */
@Component
public class SenalStoreAdapter implements SenalStore {

    private static final String GUARDAR_SENAL =
            """
            INSERT INTO gps_device_signal
              (imei, signal_at, signal_source, device_time, lat, lon, speed_kmh, accuracy_m)
            VALUES
              (:imei, :en, :fuente, :horaDelEquipo, :lat, :lon, :velocidad, :precision)
            ON CONFLICT (imei) DO UPDATE SET
              signal_at = excluded.signal_at, signal_source = excluded.signal_source,
              device_time = excluded.device_time, lat = excluded.lat, lon = excluded.lon,
              speed_kmh = excluded.speed_kmh, accuracy_m = excluded.accuracy_m
            WHERE gps_device_signal.signal_at IS NULL
              OR gps_device_signal.signal_at <= excluded.signal_at
            """;

    private static final String GUARDAR_RECHAZO =
            """
            INSERT INTO gps_device_signal (imei, rejection_at, rejection_reason)
            VALUES (:imei, :en, :motivo)
            ON CONFLICT (imei) DO UPDATE SET
              rejection_at = excluded.rejection_at, rejection_reason = excluded.rejection_reason
            WHERE gps_device_signal.rejection_at IS NULL
              OR gps_device_signal.rejection_at <= excluded.rejection_at
            """;

    private final DatabaseClient db;

    public SenalStoreAdapter(DatabaseClient db) {
        this.db = db;
    }

    @Override
    public Mono<Void> guardarSenal(String imei, SenalDeDispositivo senal) {
        LecturaAceptada lectura = senal.lectura();
        var consulta =
                db.sql(GUARDAR_SENAL)
                        .bind("imei", imei)
                        .bind("en", aOffset(senal.recibida()))
                        .bind("fuente", senal.fuente().name())
                        .bind("horaDelEquipo", aOffset(lectura.horaDelEquipo()))
                        .bind("lat", lectura.lat())
                        .bind("lon", lectura.lon())
                        .bind("velocidad", lectura.speedKmh());
        Double precision = lectura.precisionM();
        return (precision == null
                        ? consulta.bindNull("precision", Double.class)
                        : consulta.bind("precision", precision))
                .then();
    }

    @Override
    public Mono<Void> guardarRechazo(String imei, RechazoDeDispositivo rechazo) {
        return db.sql(GUARDAR_RECHAZO)
                .bind("imei", imei)
                .bind("en", aOffset(rechazo.en()))
                .bind("motivo", rechazo.motivo().name())
                .then();
    }

    @Override
    public Mono<Map<String, EstadoDeConexion>> buscar(Collection<String> imeis) {
        return db.sql("SELECT * FROM gps_device_signal WHERE imei IN (:imeis)")
                .bind("imeis", imeis)
                .map(
                        fila ->
                                Map.entry(
                                        Objects.requireNonNull(fila.get("imei", String.class)),
                                        new EstadoDeConexion(senalDe(fila), rechazoDe(fila))))
                .all()
                .collectMap(Map.Entry::getKey, Map.Entry::getValue);
    }

    private static @org.jspecify.annotations.Nullable SenalDeDispositivo senalDe(Readable fila) {
        OffsetDateTime en = fila.get("signal_at", OffsetDateTime.class);
        if (en == null) {
            return null;
        }
        return new SenalDeDispositivo(
                en.toInstant(),
                FuenteDeSenal.valueOf(
                        Objects.requireNonNull(fila.get("signal_source", String.class))),
                new LecturaAceptada(
                        Objects.requireNonNull(fila.get("device_time", OffsetDateTime.class))
                                .toInstant(),
                        Objects.requireNonNull(fila.get("lat", Double.class)),
                        Objects.requireNonNull(fila.get("lon", Double.class)),
                        Objects.requireNonNull(fila.get("speed_kmh", Double.class)),
                        fila.get("accuracy_m", Double.class)));
    }

    private static @org.jspecify.annotations.Nullable RechazoDeDispositivo rechazoDe(
            Readable fila) {
        OffsetDateTime en = fila.get("rejection_at", OffsetDateTime.class);
        if (en == null) {
            return null;
        }
        return new RechazoDeDispositivo(
                en.toInstant(),
                MotivoDeRechazo.valueOf(
                        Objects.requireNonNull(fila.get("rejection_reason", String.class))));
    }

    private static OffsetDateTime aOffset(Instant instante) {
        return OffsetDateTime.ofInstant(instante, ZoneOffset.UTC);
    }
}
