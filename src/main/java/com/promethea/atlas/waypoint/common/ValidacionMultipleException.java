package com.promethea.atlas.waypoint.common;

import java.util.List;

/** Varios datos inválidos a la vez, para que quien envía los corrija de una sola pasada. */
public class ValidacionMultipleException extends RuntimeException {

    public record ErrorDeCampo(String field, String message) {}

    private final transient List<ErrorDeCampo> errores;

    public ValidacionMultipleException(List<ErrorDeCampo> errores) {
        super("Revisa los datos ingresados.");
        this.errores = List.copyOf(errores);
    }

    public List<ErrorDeCampo> errores() {
        return errores;
    }
}
