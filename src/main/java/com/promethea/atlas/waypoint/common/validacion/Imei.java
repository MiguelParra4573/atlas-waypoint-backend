package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * IMEI de 15 dígitos con suma de Luhn válida. Nulo y blanco son válidos: manda {@code @NotBlank}.
 */
@Documented
@Constraint(validatedBy = ImeiValidator.class)
@Target({
    ElementType.METHOD,
    ElementType.FIELD,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.PARAMETER,
    ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
public @interface Imei {

    String message() default "IMEI: ingrese 15 dígitos con verificador válido";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
