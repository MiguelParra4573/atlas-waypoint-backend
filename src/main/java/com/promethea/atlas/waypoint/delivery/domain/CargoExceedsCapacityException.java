package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.ConflictException;

public class CargoExceedsCapacityException extends ConflictException {

    public CargoExceedsCapacityException(int cargaKg, int capacidadKg) {
        super(
                "La carga de la entrega ("
                        + cargaKg
                        + " kg) excede la capacidad del vehículo ("
                        + capacidadKg
                        + " kg)");
    }
}
