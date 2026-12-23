package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;

/**
 * Las formas de hora que aceptan los protocolos de Traccar: segundos o milisegundos desde la época,
 * ISO 8601 (con o sin zona) y {@code yyyy-MM-dd HH:mm:ss}. Lo que no trae zona se toma como UTC.
 */
final class MarcasDeTiempo {

    private static final DateTimeFormatter ESPACIO =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");

    private MarcasDeTiempo() {}

    /**
     * Un valor numérico menor que {@code Integer.MAX_VALUE} son segundos y uno mayor, milisegundos:
     * la misma regla del decodificador OsmAnd de Traccar.
     */
    static Instant aInstante(String texto) {
        String limpio = texto.trim();
        try {
            if (limpio.matches("-?\\d+(\\.\\d+)?")) {
                double valor = Double.parseDouble(limpio);
                return valor < Integer.MAX_VALUE
                        ? Instant.ofEpochMilli(Math.round(valor * 1000))
                        : Instant.ofEpochMilli((long) valor);
            }
            if (limpio.contains("T")) {
                return limpio.matches(".*(Z|[+-]\\d{2}(:?\\d{2})?)$")
                        ? OffsetDateTime.parse(limpio).toInstant()
                        : LocalDateTime.parse(limpio).toInstant(ZoneOffset.UTC);
            }
            return LocalDateTime.parse(limpio, ESPACIO).toInstant(ZoneOffset.UTC);
        } catch (DateTimeParseException | ArithmeticException e) {
            throw new LecturaInvalidaException("La hora no tiene un formato conocido: " + texto);
        }
    }
}
