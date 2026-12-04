package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class DuplicatePlateException extends BusinessRuleException {

    public DuplicatePlateException(String plate) {
        super("La placa " + plate + " ya pertenece a otro vehículo registrado");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("plate");
    }
}
