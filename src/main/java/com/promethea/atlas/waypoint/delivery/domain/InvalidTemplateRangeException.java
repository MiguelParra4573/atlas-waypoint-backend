package com.promethea.atlas.waypoint.delivery.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class InvalidTemplateRangeException extends BusinessRuleException {

    public InvalidTemplateRangeException() {
        super("La hora de fin debe ser posterior a la de inicio dentro del mismo día");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("endTime");
    }
}
