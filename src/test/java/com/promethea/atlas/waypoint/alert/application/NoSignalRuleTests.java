package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class NoSignalRuleTests {

    private final NoSignalRule regla = new NoSignalRule();
    private final PosicionEvaluada posicion =
            new PosicionEvaluada(
                    UUID.randomUUID(), OffsetDateTime.parse("2026-12-15T10:00:00Z"), 0, 0, 10d);

    @Test
    void unaPosicionNuncaCreaLaAlerta() {
        assertThat(regla.tipo()).isEqualTo(AlertType.NO_SIGNAL);
        StepVerifier.create(regla.evaluar(posicion)).verifyComplete();
    }

    @Test
    void cualquierPosicionCierraLaAlerta() {
        StepVerifier.create(regla.cesa(posicion)).expectNext(true).verifyComplete();
    }
}
