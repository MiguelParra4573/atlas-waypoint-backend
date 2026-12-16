package com.promethea.atlas.waypoint.telemetry.infrastructure.messaging;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.telemetry.domain.MensajeInvalidoException;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class TelemetryEventTests {

    private static final UUID VEHICULO = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final Instant TS = Instant.parse("2026-12-15T10:00:00Z");

    @Test
    void convierteLosTiposDeLaColumna() {
        TelemetryEvent evento = new TelemetryEvent(1, VEHICULO, TS, -12.05, -77.04, 40.0, 359.6);

        Position posicion = evento.aPosicion();

        assertThat(posicion.vehicleId()).isEqualTo(VEHICULO);
        assertThat(posicion.ts()).isEqualTo(TS.atOffset(ZoneOffset.UTC));
        assertThat(posicion.ts().getOffset()).isEqualTo(ZoneOffset.UTC);
        assertThat(posicion.lat()).isEqualByComparingTo(new BigDecimal("-12.05"));
        assertThat(posicion.lon()).isEqualByComparingTo(new BigDecimal("-77.04"));
        assertThat(posicion.speedKmh()).isEqualByComparingTo(new BigDecimal("40"));
        assertThat(posicion.headingDeg()).isEqualTo((short) 360);
    }

    @Test
    void otraVersionEsInvalida() {
        TelemetryEvent evento = new TelemetryEvent(2, VEHICULO, TS, -12.05, -77.04, 40.0, 90.0);

        assertThatThrownBy(evento::aPosicion).isInstanceOf(MensajeInvalidoException.class);
    }

    @Test
    void sinCampoObligatorioEsInvalido() {
        TelemetryEvent sinVehiculo = new TelemetryEvent(1, null, TS, -12.05, -77.04, 40.0, 90.0);
        TelemetryEvent sinTs = new TelemetryEvent(1, VEHICULO, null, -12.05, -77.04, 40.0, 90.0);
        TelemetryEvent sinOpcionales =
                new TelemetryEvent(1, VEHICULO, TS, -12.05, -77.04, null, null);

        assertThatThrownBy(sinVehiculo::aPosicion).isInstanceOf(MensajeInvalidoException.class);
        assertThatThrownBy(sinTs::aPosicion).isInstanceOf(MensajeInvalidoException.class);
        Position posicion = sinOpcionales.aPosicion();
        assertThat(posicion.speedKmh()).isNull();
        assertThat(posicion.headingDeg()).isNull();
    }
}
