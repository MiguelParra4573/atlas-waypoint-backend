package com.promethea.atlas.waypoint.simulator.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.junit.jupiter.api.Test;

class VehiculoSimuladoTests {

    private static final Instant INICIO = Instant.parse("2026-12-15T10:00:00Z");
    private static final Duration TRES_SEGUNDOS = Duration.ofSeconds(3);
    private static final Ruta RUTA =
            new Ruta("norte", List.of(new PuntoDeRuta(0, 0), new PuntoDeRuta(1, 0)));

    private final UUID id = UUID.randomUUID();

    @Test
    void sinRuidoAvanzaYPublicaUna() {
        VehiculoSimulado vehiculo = vehiculo(ConfiguracionDeRuido.sinRuido());

        Paso primero = vehiculo.paso(INICIO, TRES_SEGUNDOS);
        Paso segundo = vehiculo.paso(INICIO.plus(TRES_SEGUNDOS), TRES_SEGUNDOS);

        assertThat(primero.aPublicar()).hasSize(1);
        assertThat(segundo.aPublicar()).hasSize(1);
        Lectura a = primero.aPublicar().get(0);
        Lectura b = segundo.aPublicar().get(0);
        assertThat(a.vehicleId()).isEqualTo(id);
        assertThat(b.speedKmh()).isGreaterThan(a.speedKmh());
        assertThat(b.lat()).isGreaterThan(a.lat());
        assertThat(primero.ruido().tipo()).isEqualTo(TipoDeRuido.NINGUNO);
    }

    @Test
    void duplicadoPublicaDosVecesElMismoTs() {
        VehiculoSimulado vehiculo = vehiculo(new ConfiguracionDeRuido(0, 0, 1, 0, 90, 1, 1));

        Paso paso = vehiculo.paso(INICIO, TRES_SEGUNDOS);

        assertThat(paso.aPublicar()).hasSize(2);
        assertThat(paso.aPublicar().get(0)).isEqualTo(paso.aPublicar().get(1));
        assertThat(paso.ruido().tipo()).isEqualTo(TipoDeRuido.DUPLICADO);
    }

    @Test
    void desordenSueltaLaRetenidaDespues() {
        VehiculoSimulado vehiculo = vehiculo(new ConfiguracionDeRuido(0, 0, 0, 1, 90, 1, 1));

        Paso retiene = vehiculo.paso(INICIO, TRES_SEGUNDOS);
        Paso suelta = vehiculo.paso(INICIO.plus(TRES_SEGUNDOS), TRES_SEGUNDOS);

        assertThat(retiene.aPublicar()).isEmpty();
        assertThat(retiene.desordenada()).isFalse();
        assertThat(suelta.desordenada()).isTrue();
        assertThat(suelta.aPublicar()).hasSize(2);
        assertThat(suelta.aPublicar().get(0).ts()).isEqualTo(INICIO.plus(TRES_SEGUNDOS));
        assertThat(suelta.aPublicar().get(1).ts()).isEqualTo(INICIO);
    }

    @Test
    void paradaNoAvanzaYVaACero() {
        VehiculoSimulado vehiculo = vehiculo(new ConfiguracionDeRuido(0, 1, 0, 0, 90, 1, 5));

        Lectura a = vehiculo.paso(INICIO, TRES_SEGUNDOS).aPublicar().get(0);
        Lectura b = vehiculo.paso(INICIO.plus(TRES_SEGUNDOS), TRES_SEGUNDOS).aPublicar().get(0);

        assertThat(a.speedKmh()).isZero();
        assertThat(b.speedKmh()).isZero();
        assertThat(b.lat()).isEqualTo(a.lat());
        assertThat(b.lon()).isEqualTo(a.lon());
    }

    @Test
    void excesoSuperaElLimite() {
        VehiculoSimulado vehiculo = vehiculo(new ConfiguracionDeRuido(1, 0, 0, 0, 90, 3, 1));

        List<Double> velocidades =
                IntStream.range(0, 6)
                        .mapToObj(
                                i ->
                                        vehiculo.paso(
                                                        INICIO.plus(TRES_SEGUNDOS.multipliedBy(i)),
                                                        TRES_SEGUNDOS)
                                                .aPublicar()
                                                .get(0)
                                                .speedKmh())
                        .toList();

        assertThat(velocidades).isSorted();
        assertThat(velocidades.get(5)).isEqualTo(90 * VehiculoSimulado.FACTOR_EXCESO);
    }

    @Test
    void laSalidaNoCambiaElRuidoDeLaSemilla() {
        ConfiguracionDeRuido ruido = new ConfiguracionDeRuido(0.2, 0.1, 0.1, 0.1, 90, 3, 3);
        VehiculoSimulado delInicio = new VehiculoSimulado(id, RUTA, 0, 42, ruido);
        VehiculoSimulado deLaMitad = new VehiculoSimulado(id, RUTA, 0.5, 42, ruido);

        for (int i = 0; i < 200; i++) {
            Instant ahora = INICIO.plusSeconds(3L * i);
            assertThat(deLaMitad.paso(ahora, TRES_SEGUNDOS).ruido())
                    .isEqualTo(delInicio.paso(ahora, TRES_SEGUNDOS).ruido());
        }
    }

    private VehiculoSimulado vehiculo(ConfiguracionDeRuido config) {
        return new VehiculoSimulado(id, RUTA, 0, 42, config);
    }
}
