package com.promethea.atlas.waypoint.common.validacion;

import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Regla única del nombre de persona (ficha T02). Sin Spring: lo usan el validador y los DTO.
 *
 * <p>Se admiten las marcas combinantes ({@code \p{M}}) porque una tilde puede llegar descompuesta,
 * como letra seguida de su acento.
 */
public final class NombresPersona {

    private static final Pattern PERMITIDOS = Pattern.compile("[\\p{L}\\p{M} .'’-]+");

    private NombresPersona() {}

    /** Verdadero si solo trae caracteres permitidos y al menos una letra. */
    public static boolean esValido(@Nullable String nombre) {
        return nombre != null
                && PERMITIDOS.matcher(nombre).matches()
                && nombre.codePoints().anyMatch(Character::isLetter);
    }
}
