package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Placa ecuatoriana: {@code ABC-123} o {@code ABC-1234}, con la primera letra de provincia. Se
 * compara tras recortar y pasar a mayúsculas. Nulo y blanco son válidos: de eso se encarga
 * {@code @NotBlank}, para no repetir el error sobre el mismo campo.
 */
@Documented
@Constraint(validatedBy = PlacaValidator.class)
@Target({
    ElementType.METHOD,
    ElementType.FIELD,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.PARAMETER,
    ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
public @interface Placa {

    String message() default "Placa: use ABC-123 o ABC-1234, con una letra de provincia válida";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
