package com.promethea.atlas.waypoint.telemetry.domain;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Lectura de telemetría histórica.
 *
 * <p>Los dos timestamps son distintos a propósito: {@code ts} es la hora del dispositivo y viene en
 * el evento de Kafka, y forma parte de la clave de idempotencia {@code (vehicleId, ts)}; {@code
 * ingestedAt} es la hora en que la ingesta persistió la lectura. La diferencia entre ambos es la
 * latencia del pipeline, y es lo que permite tratar los mensajes desordenados.
 */
@Table("position")
public record Position(
        @Id @Nullable Long id,
        UUID vehicleId,
        OffsetDateTime ts,
        @CreatedDate @Nullable OffsetDateTime ingestedAt,
        BigDecimal lat,
        BigDecimal lon,
        @Nullable BigDecimal speedKmh,
        @Nullable Short headingDeg) {

    /**
     * Una lectura recién llegada de Kafka, todavía sin id ni hora de ingesta. El {@code ts} se
     * recorta a microsegundos, la precisión de {@code timestamptz}: con más decimales Postgres lo
     * redondea, la clave {@code (vehicleId, ts)} que devuelve el INSERT ya no coincide con la de la
     * lectura y una posición nueva se tomaría por duplicada.
     */
    public static Position deTelemetria(
            UUID vehicleId,
            OffsetDateTime ts,
            BigDecimal lat,
            BigDecimal lon,
            @Nullable BigDecimal speedKmh,
            @Nullable Short headingDeg) {
        return new Position(
                null,
                vehicleId,
                ts.truncatedTo(ChronoUnit.MICROS),
                null,
                lat,
                lon,
                speedKmh,
                headingDeg);
    }

    /** Casi detenido: insumo de {@code LONG_STOP} y del KPI de tiempo detenido. */
    public boolean detenido() {
        return speedKmh != null && speedKmh.doubleValue() < 1d;
    }
}
