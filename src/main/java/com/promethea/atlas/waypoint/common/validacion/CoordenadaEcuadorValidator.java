package com.promethea.atlas.waypoint.common.validacion;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import org.jspecify.annotations.Nullable;

public class CoordenadaEcuadorValidator
        implements ConstraintValidator<CoordenadaEcuador, @Nullable Number> {

    private CoordenadaEcuador.Eje eje = CoordenadaEcuador.Eje.LATITUD;

    @Override
    public void initialize(CoordenadaEcuador anotacion) {
        this.eje = anotacion.eje();
    }

    @Override
    public boolean isValid(@Nullable Number valor, ConstraintValidatorContext contexto) {
        if (valor == null) {
            return true;
        }
        double coordenada = valor.doubleValue();
        return eje == CoordenadaEcuador.Eje.LATITUD
                ? CoordenadasEcuador.latitudValida(coordenada)
                : CoordenadasEcuador.longitudValida(coordenada);
    }
}
