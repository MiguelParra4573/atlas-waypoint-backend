package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class InvalidAssignmentPeriodException extends BusinessRuleException {

    public InvalidAssignmentPeriodException(String message) {
        super(message);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("endedAt");
    }
}
