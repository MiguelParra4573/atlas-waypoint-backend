package com.promethea.atlas.waypoint.common;

import java.util.Optional;

/** Un parámetro de filtro de un listado trae un valor que no se entiende: 422 con su nombre. */
public class FiltroInvalidoException extends BusinessRuleException {

    private final String parametro;

    public FiltroInvalidoException(String parametro, String mensaje, String valor) {
        super(mensaje, valor);
        this.parametro = parametro;
    }

    @Override
    public Optional<String> campo() {
        return Optional.of(parametro);
    }
}
