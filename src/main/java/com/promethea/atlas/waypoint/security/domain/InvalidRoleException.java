package com.promethea.atlas.waypoint.security.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** El rol pedido no está en el catálogo de roles de la base. Sale como 422 con "field":"role". */
public class InvalidRoleException extends BusinessRuleException {
    public InvalidRoleException(String rol) {
        super("Rol inválido: " + rol + ". No existe en el catálogo de roles.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("role");
    }
}
