package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/** La carga no cabe en el vehículo. Sale como 422 con "field":"cargoKg". */
public class CargoExceedsCapacityException extends BusinessRuleException {

    public CargoExceedsCapacityException(int cargaKg, int capacidadKg) {
        super(
                "La carga de la entrega ("
                        + cargaKg
                        + " kg) excede la capacidad del vehículo ("
                        + capacidadKg
                        + " kg)");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("cargoKg");
    }
}
