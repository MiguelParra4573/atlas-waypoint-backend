package com.promethea.atlas.waypoint.common;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.Arrays;
import java.util.Locale;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lee los parámetros opcionales de un listado. Ausente o en blanco es «sin filtro» (nulo); un valor
 * que no se entiende es un {@link FiltroInvalidoException}.
 */
public final class ParametrosDeFiltro {

    /** Largo máximo de una búsqueda de texto. */
    public static final int TEXTO_MAXIMO = 100;

    private ParametrosDeFiltro() {}

    public static @Nullable String texto(String parametro, @Nullable String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        String texto = valor.strip();
        // Un carácter de control (el nulo, sobre todo) haría fallar la consulta en Postgres.
        if (texto.length() > TEXTO_MAXIMO || texto.chars().anyMatch(Character::isISOControl)) {
            throw new FiltroInvalidoException(parametro, "El texto de búsqueda no es válido.");
        }
        return texto;
    }

    public static @Nullable UUID uuid(String parametro, @Nullable String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            return UUID.fromString(valor.strip());
        } catch (IllegalArgumentException e) {
            throw new FiltroInvalidoException(
                    parametro, "El identificador del filtro no es válido.");
        }
    }

    /** Un valor del enumerado, sin distinguir mayúsculas; {@code all} es sin filtro. */
    public static <E extends Enum<E>> @Nullable E opcion(
            Class<E> tipo, String parametro, @Nullable String valor) {
        if (valor == null || valor.isBlank() || "all".equalsIgnoreCase(valor.strip())) {
            return null;
        }
        String nombre = valor.strip().toUpperCase(Locale.ROOT);
        return Arrays.stream(tipo.getEnumConstants())
                .filter(e -> e.name().equals(nombre))
                .findFirst()
                .orElseThrow(
                        () ->
                                new FiltroInvalidoException(
                                        parametro, "El valor del filtro no es válido."));
    }

    /** {@code true}, {@code false} o {@code all} (sin filtro). */
    public static @Nullable Boolean siNo(String parametro, @Nullable String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        return switch (valor.strip().toLowerCase(Locale.ROOT)) {
            case "true" -> true;
            case "false" -> false;
            case "all" -> null;
            default ->
                    throw new FiltroInvalidoException(
                            parametro, "El valor del filtro no es válido.");
        };
    }

    /** Un día {@code AAAA-MM-DD}. */
    public static @Nullable LocalDate fecha(String parametro, @Nullable String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            LocalDate fecha = LocalDate.parse(valor.strip());
            if (fecha.getYear() >= 1 && fecha.getYear() <= 9999) {
                return fecha;
            }
        } catch (DateTimeParseException e) {
            // Cae al error de abajo.
        }
        throw new FiltroInvalidoException(parametro, "La fecha del filtro no es válida.");
    }

    /** Un instante ISO 8601 con zona, por ejemplo {@code 2026-12-01T00:00:00-05:00}. */
    public static @Nullable OffsetDateTime instante(String parametro, @Nullable String valor) {
        if (valor == null || valor.isBlank()) {
            return null;
        }
        try {
            OffsetDateTime instante = OffsetDateTime.parse(valor.strip());
            // Fuera de este margen la base no puede guardar la fecha.
            if (instante.getYear() >= 1 && instante.getYear() <= 9999) {
                return instante;
            }
        } catch (DateTimeParseException e) {
            // Cae al error de abajo.
        }
        throw new FiltroInvalidoException(parametro, "La fecha del filtro no es válida.");
    }
}
