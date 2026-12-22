package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El cambio de contraseña no cumple una regla; sale como 422 con el campo culpable. */
public class InvalidPasswordChangeException extends BusinessRuleException {

    private final String campo;

    private InvalidPasswordChangeException(String campo, String mensaje) {
        super(mensaje);
        this.campo = campo;
    }

    public static InvalidPasswordChangeException actualIncorrecta() {
        return new InvalidPasswordChangeException(
                "currentPassword", "La contraseña actual no es correcta");
    }

    public static InvalidPasswordChangeException igualALaActual() {
        return new InvalidPasswordChangeException(
                "newPassword", "La contraseña nueva debe ser distinta de la actual");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(campo);
    }
}
