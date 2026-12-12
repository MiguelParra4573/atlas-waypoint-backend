package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

public class DuplicateDocumentException extends BusinessRuleException {
    public DuplicateDocumentException(String message) {
        super(message);
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("document");
    }
}
