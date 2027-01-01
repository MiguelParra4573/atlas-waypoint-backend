package com.promethea.atlas.waypoint.security.domain;

import java.time.OffsetDateTime;
import java.util.UUID;

/**
 * Enlace de un solo uso con el que un usuario pone su contraseña sin pasar por un administrador.
 *
 * @param tokenHash huella del secreto que viaja en el correo; el secreto no se guarda
 * @param credentialHash huella del correo y la contraseña que había al emitirlo: si cualquiera de
 *     los dos cambia, también al usar el enlace, deja de servir
 */
public record EnlaceDeAcceso(
        UUID userId,
        String tokenHash,
        String credentialHash,
        OffsetDateTime expiresAt,
        OffsetDateTime createdAt) {

    public boolean vigente(OffsetDateTime ahora) {
        return ahora.isBefore(expiresAt);
    }
}
