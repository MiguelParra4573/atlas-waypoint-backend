package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Nombre de persona: letras (con tildes y ñ), espacios, punto, guion y apóstrofo, con al menos una
 * letra. Nulo y blanco son válidos: de eso se encarga {@code @NotBlank}, para no repetir el error
 * sobre el mismo campo.
 */
@Documented
@Constraint(validatedBy = NombrePersonaValidator.class)
@Target({
    ElementType.METHOD,
    ElementType.FIELD,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.PARAMETER,
    ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
public @interface NombrePersona {

    String message() default
            "Nombre: usa solo letras, espacios, punto, guion o apóstrofo, con al menos una letra";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
