package com.promethea.atlas.waypoint.common.validacion;

import java.util.Locale;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Regla única de la placa ecuatoriana: tres letras, guion y tres o cuatro dígitos, con la primera
 * letra como código de provincia vigente (ficha T02). Sin Spring: lo usan el validador, los DTO y
 * los servicios.
 */
public final class Placas {

    /** Letras de provincia: A Azuay, B Bolívar, U Cañar, C Carchi, X Cotopaxi, etc. */
    private static final String PROVINCIAS = "ABUCXHOEWGILRMVNSPKQTZYJ";

    private static final Pattern FORMATO = Pattern.compile("^[A-Z]{3}-\\d{3,4}$");

    private Placas() {}

    /** Recorta y pasa a mayúsculas; deja el nulo como nulo. */
    public static @Nullable String normalizar(@Nullable String placa) {
        return placa == null ? null : placa.strip().toUpperCase(Locale.ROOT);
    }

    /** Verdadero si la placa, ya normalizada, cumple el formato y la letra de provincia. */
    public static boolean esValida(@Nullable String placa) {
        String normalizada = normalizar(placa);
        return normalizada != null
                && FORMATO.matcher(normalizada).matches()
                && PROVINCIAS.indexOf(normalizada.charAt(0)) >= 0;
    }
}
