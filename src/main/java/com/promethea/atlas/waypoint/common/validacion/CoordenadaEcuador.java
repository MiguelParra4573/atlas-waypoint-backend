package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.Documented;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Una coordenada dentro de Ecuador: latitud {@code -5.02..1.46} o longitud {@code -81.1..-75.18}
 * según {@link #eje()}. Va sobre cada campo numérico, así el error sale con el {@code field} de la
 * coordenada mala. Nulo es válido: manda {@code @NotNull}.
 */
@Documented
@Constraint(validatedBy = CoordenadaEcuadorValidator.class)
@Target({
    ElementType.METHOD,
    ElementType.FIELD,
    ElementType.ANNOTATION_TYPE,
    ElementType.CONSTRUCTOR,
    ElementType.PARAMETER,
    ElementType.TYPE_USE
})
@Retention(RetentionPolicy.RUNTIME)
public @interface CoordenadaEcuador {

    enum Eje {
        LATITUD,
        LONGITUD
    }

    Eje eje();

    String message() default
            "Coordenada fuera de Ecuador: latitud -5.02 a 1.46, longitud -81.1 a -75.18";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
