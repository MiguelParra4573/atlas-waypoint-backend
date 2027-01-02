package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** La lista pegada pasa del tope de filas (G-WPT-062): 422. */
public class PackageListTooLargeException extends BusinessRuleException {

    public PackageListTooLargeException(int maximo) {
        super("La lista no puede tener más de " + maximo + " filas: pégala por partes.");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("rows");
    }
}
