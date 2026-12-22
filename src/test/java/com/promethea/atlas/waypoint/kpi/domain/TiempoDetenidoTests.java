package com.promethea.atlas.waypoint.kpi.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

/** Prueba unitaria del KPI 3, con muestras escritas a mano. */
class TiempoDetenidoTests {

    private static final OffsetDateTime BASE = OffsetDateTime.parse("2026-12-15T10:00:00Z");
    private static final UUID A = UUID.randomUUID();
    private static final UUID B = UUID.randomUUID();

    private static MuestraDePosicion muestra(
            UUID vehiculo, long segundo, @Nullable Double velocidad) {
        return new MuestraDePosicion(vehiculo, BASE.plusSeconds(segundo), 4.6, -74.1, velocidad);
    }

    @Test
    void cuentaParadasCortas() {
        var total = TiempoDetenido.sumar(List.of(muestra(A, 0, 0.0), muestra(A, 60, 50.0)));

        assertThat(total).isEqualTo(Duration.ofMinutes(1));
    }

    @Test
    void noMezclaVehiculos() {
        var total = TiempoDetenido.sumar(List.of(muestra(A, 0, 0.0), muestra(B, 300, 40.0)));

        assertThat(total).isEqualTo(Duration.ZERO);
    }

    @Test
    void ordenaPorHoraAntesDeSumar() {
        var ordenadas = List.of(muestra(A, 0, 0.0), muestra(A, 60, 0.0), muestra(A, 120, 50.0));
        var desordenadas = List.of(muestra(A, 120, 50.0), muestra(A, 0, 0.0), muestra(A, 60, 0.0));

        assertThat(TiempoDetenido.sumar(desordenadas))
                .isEqualTo(TiempoDetenido.sumar(ordenadas))
                .isEqualTo(Duration.ofMinutes(2));
    }

    @Test
    void sinVelocidadNoCuentaComoDetenido() {
        var sinVelocidad = muestra(A, 0, null);

        assertThat(sinVelocidad.detenida()).isFalse();
        assertThat(TiempoDetenido.sumar(List.of(sinVelocidad, muestra(A, 60, 0.0))))
                .isEqualTo(Duration.ZERO);
    }
}
