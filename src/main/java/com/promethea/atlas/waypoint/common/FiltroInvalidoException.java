package com.promethea.atlas.waypoint.common;

import java.util.Optional;

/**
 * Un parámetro de filtro de un listado trae un valor que no se entiende: 422 con su nombre. No
 * guarda el valor: la referencia de un error va al log, y ese texto lo escribe quien hace la
 * petición.
 */
public class FiltroInvalidoException extends BusinessRuleException {

    private final String parametro;

    public FiltroInvalidoException(String parametro, String mensaje) {
        super(mensaje);
        this.parametro = parametro;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(parametro);
    }
}
