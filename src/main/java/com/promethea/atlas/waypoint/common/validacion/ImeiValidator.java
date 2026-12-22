package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class ImeiValidator implements ConstraintValidator<Imei, @Nullable String> {

    @Override
    public boolean isValid(@Nullable String valor, ConstraintValidatorContext contexto) {
        return valor == null || valor.isBlank() || Imeis.esValido(valor);
    }
}
