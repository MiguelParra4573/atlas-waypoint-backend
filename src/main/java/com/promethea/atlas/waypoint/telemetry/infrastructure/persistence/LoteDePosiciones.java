package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import com.promethea.atlas.waypoint.telemetry.application.HistorialDePosiciones;
import com.promethea.atlas.waypoint.telemetry.application.IngestaProperties;
import com.promethea.atlas.waypoint.telemetry.application.TelemetriaProperties;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.r2dbc.core.DatabaseClient;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;
import reactor.core.publisher.Sinks;

@Component
public class LoteDePosiciones implements HistorialDePosiciones {

    private static final Logger log = LoggerFactory.getLogger(LoteDePosiciones.class);

    private final DatabaseClient db;
    private final Sinks.Many<Pendiente> entrada;
    private final Duration timeoutEscritura;

    public LoteDePosiciones(
            DatabaseClient db, TelemetriaProperties propiedades, IngestaProperties ingesta) {
        this.db = db;
        this.timeoutEscritura = ingesta.timeoutEscritura();
        this.entrada = Sinks.many().unicast().onBackpressureBuffer();
        // fairBackpressure = true: sin él, el temporizador de bufferTimeout emite un lote aunque
        // concatMap no lo haya pedido (escritura anterior en curso y cola llena, p. ej. con el
        // backlog de Kafka al reiniciar), falla con OverflowException y este flujo muere: la
        // ingesta deja de guardar sin volver a intentarlo.
        entrada.asFlux()
                .bufferTimeout(propiedades.tamanoLote(), propiedades.ventanaLote(), true)
                .concatMap(this::escribir)
                .subscribe(
                        lote -> {},
                        error -> log.error("El flujo del lote de posiciones terminó", error));
    }

    public record Pendiente(Position posicion, Sinks.One<Boolean> respuesta) {}

    @Override
    public Mono<Boolean> guardar(Position posicion) {
        return Mono.create(
                sink -> {
                    Sinks.One<Boolean> respuesta = Sinks.one();
                    entrada.emitNext(
                            new Pendiente(posicion, respuesta),
                            Sinks.EmitFailureHandler.busyLooping(Duration.ofSeconds(1)));
                    respuesta.asMono().subscribe(sink::success, sink::error);
                });
    }

    /** Cero es sin tope: el comportamiento de antes de G-WPT-020. */
    private <T> Mono<T> conTimeout(Mono<T> escritura) {
        return timeoutEscritura.isZero() ? escritura : escritura.timeout(timeoutEscritura);
    }

    private Mono<Void> escribir(List<Pendiente> lote) {
        if (lote.isEmpty()) {
            return Mono.empty();
        }

        StringBuilder sql =
                new StringBuilder(
                        "INSERT INTO position (vehicle_id, ts, lat, lon, speed_kmh, heading_deg)"
                                + " VALUES ");
        for (int i = 0; i < lote.size(); i++) {
            sql.append(String.format("(:v%d, :t%d, :a%d, :o%d, :s%d, :h%d)", i, i, i, i, i, i));
            if (i < lote.size() - 1) {
                sql.append(", ");
            }
        }
        sql.append(" ON CONFLICT (vehicle_id, ts) DO NOTHING RETURNING vehicle_id, ts");

        DatabaseClient.GenericExecuteSpec executeSpec = db.sql(sql.toString());
        for (int i = 0; i < lote.size(); i++) {
            Position p = lote.get(i).posicion();
            executeSpec =
                    executeSpec
                            .bind(String.format("v%d", i), p.vehicleId())
                            .bind(String.format("t%d", i), p.ts())
                            .bind(String.format("a%d", i), p.lat())
                            .bind(String.format("o%d", i), p.lon());
            executeSpec =
                    p.speedKmh() != null
                            ? executeSpec.bind(String.format("s%d", i), p.speedKmh())
                            : executeSpec.bindNull(String.format("s%d", i), BigDecimal.class);
            executeSpec =
                    p.headingDeg() != null
                            ? executeSpec.bind(String.format("h%d", i), p.headingDeg())
                            : executeSpec.bindNull(String.format("h%d", i), Short.class);
        }
        return executeSpec
                .fetch()
                .all()
                .collectList()
                .transform(this::conTimeout)
                .flatMap(
                        rows -> {
                            Set<String> nuevos = new HashSet<>();
                            for (var row : rows) {
                                String key =
                                        row.get("vehicle_id")
                                                + "_"
                                                + ((OffsetDateTime)
                                                                Objects.requireNonNull(
                                                                        row.get("ts")))
                                                        .toInstant();
                                nuevos.add(key);
                            }
                            for (Pendiente pendiente : lote) {
                                String key =
                                        pendiente.posicion().vehicleId()
                                                + "_"
                                                + pendiente.posicion().ts().toInstant();
                                if (nuevos.remove(key)) {
                                    pendiente.respuesta().tryEmitValue(true);
                                } else {
                                    pendiente.respuesta().tryEmitValue(false);
                                }
                            }
                            return Mono.empty();
                        })
                .onErrorResume(
                        error -> {
                            for (Pendiente pendiente : lote) {
                                pendiente.respuesta().tryEmitError(error);
                            }
                            return Mono.empty();
                        })
                .then();
    }
}
