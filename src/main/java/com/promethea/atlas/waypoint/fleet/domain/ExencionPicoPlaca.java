package com.promethea.atlas.waypoint.fleet.domain;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Por qué un vehículo no tiene pico y placa, y hasta cuándo.
 *
 * @param validUntil último día en que vale, incluido; nulo si no vence. Puede ser pasado: la
 *     exención queda registrada como vencida
 */
public record ExencionPicoPlaca(String reason, @Nullable LocalDate validUntil) {

    public static final int MOTIVO_MAXIMO = 120;

    /** El «hoy» con el que se mira la vigencia es el de Ecuador. */
    public static final ZoneId ZONA = ZoneId.of("America/Guayaquil");

    /** Al menos una letra o un número. */
    public static final String MOTIVO_CON_CONTENIDO = "(?s).*[\\p{L}\\p{N}].*";

    private static final Pattern CON_CONTENIDO = Pattern.compile(MOTIVO_CON_CONTENIDO);

    public ExencionPicoPlaca {
        reason = reason.strip();
        if (reason.length() > MOTIVO_MAXIMO || !CON_CONTENIDO.matcher(reason).matches()) {
            throw new IllegalArgumentException("Motivo de exención inválido: " + reason);
        }
    }

    public boolean vigenteEn(LocalDate fecha) {
        return validUntil == null || !fecha.isAfter(validUntil);
    }
}
