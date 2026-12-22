package com.promethea.atlas.waypoint.common.observabilidad;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;

/** Validación del correlationId, sin Spring. */
class CorrelationIdTests {

    @Test
    void unUuidEsValido() {
        assertThat(CorrelationId.esValido(UUID.randomUUID().toString())).isTrue();
        assertThat(CorrelationId.esValido("pedido-42")).isTrue();
    }

    @Test
    void rechazaLoQuePodriaEnsuciarElLog() {
        assertThat(CorrelationId.esValido(null)).isFalse();
        assertThat(CorrelationId.esValido("")).isFalse();
        assertThat(CorrelationId.esValido("a".repeat(65))).isFalse();
        assertThat(CorrelationId.esValido("a\nINFO falso")).isFalse();
        assertThat(CorrelationId.esValido("id con espacios")).isFalse();
    }
}
