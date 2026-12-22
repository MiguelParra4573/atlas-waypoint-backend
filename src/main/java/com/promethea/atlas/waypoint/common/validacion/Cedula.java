package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Cédula ecuatoriana de diez dígitos con verificador módulo 10. Espacios y guiones se ignoran. Nulo
 * y blanco son válidos: la obligatoriedad la dicta {@code @NotBlank} donde haga falta.
 */
@Documented
@Constraint(validatedBy = CedulaValidator.class)
@Target({
    ElementType.METHOD,
    ElementType.FIELD,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.PARAMETER,
    ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
public @interface Cedula {

    String message() default "Cédula: ingrese 10 dígitos de una cédula ecuatoriana válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
