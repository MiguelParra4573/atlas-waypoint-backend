package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Celular ecuatoriano: diez dígitos que empiezan por 09. También se acepta con {@code +593}, y los
 * espacios y guiones se ignoran. Nulo y blanco son válidos: la obligatoriedad la dicta
 * {@code @NotBlank} donde haga falta.
 */
@Documented
@Constraint(validatedBy = CelularValidator.class)
@Target({
    ElementType.METHOD,
    ElementType.FIELD,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.PARAMETER,
    ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
public @interface Celular {

    String message() default
            "Celular: ingresa 10 dígitos que empiecen con 09, o el número con +593";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
