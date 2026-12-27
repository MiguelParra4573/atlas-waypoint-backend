package com.promethea.atlas.waypoint.place.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/**
 * El texto a buscar es demasiado corto o demasiado largo. No guarda lo que se buscó: la referencia
 * de un error va al log, y las búsquedas no se registran.
 */
public class InvalidPlaceSearchException extends BusinessRuleException {

    public InvalidPlaceSearchException(String mensaje) {
        super(mensaje);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("q");
    }
}
