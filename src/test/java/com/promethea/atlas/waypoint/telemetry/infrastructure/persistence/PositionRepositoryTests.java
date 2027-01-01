package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRow;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.dao.DataIntegrityViolationException;
import reactor.test.StepVerifier;

/**
 * La idempotencia de la ingesta descansa en el índice único {@code (vehicle_id, ts)}: un reinicio
 * del consumidor que reprocese un lote no debe duplicar filas. Se verifica contra la base, no con
 * una comprobación en memoria.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PositionRepositoryTests {

    @Autowired DatabaseCleaner limpiador;

    @Autowired PositionRepository posiciones;

    @Autowired VehicleRepository vehiculos;

    VehicleRow vehiculo;
    VehicleRow otroVehiculo;
    OffsetDateTime ahora;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo = vehiculos.save(VehicleRows.nueva("POS001", "VAN", 1000)).block();
        otroVehiculo = vehiculos.save(VehicleRows.nueva("POS002", "VAN", 1000)).block();
        ahora = OffsetDateTime.now(ZoneOffset.UTC);
    }

    private Position lectura(VehicleRow v, OffsetDateTime ts, String velocidad) {
        return Position.deTelemetria(
                v.id(),
                ts,
                new BigDecimal("4.710000"),
                new BigDecimal("-74.070000"),
                new BigDecimal(velocidad),
                (short) 90);
    }

    @Test
    void rechazaLaMismaLecturaDosVeces() {
        posiciones.save(lectura(vehiculo, ahora, "45.0")).block();

        StepVerifier.create(posiciones.save(lectura(vehiculo, ahora, "46.0")))
                .expectError(DataIntegrityViolationException.class)
                .verify();
    }

    @Test
    void registraLosDosTimestamps() {
        OffsetDateTime tsDispositivo = ahora.minusMinutes(3);

        StepVerifier.create(posiciones.save(lectura(vehiculo, tsDispositivo, "50.0")))
                .assertNext(
                        guardada -> {
                            assertThat(guardada.id()).isNotNull();
                            assertThat(guardada.ts())
                                    .isEqualTo(tsDispositivo.truncatedTo(ChronoUnit.MICROS));
                            assertThat(guardada.ingestedAt()).isAfter(tsDispositivo);
                        })
                .verifyComplete();
    }

    @Test
    void devuelveElRecorridoOrdenadoPorHoraDelDispositivo() {
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(1), "30.0")).block();
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(3), "10.0")).block();
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(2), "20.0")).block();
        posiciones.save(lectura(otroVehiculo, ahora.minusMinutes(2), "99.0")).block();

        StepVerifier.create(
                        posiciones
                                .findRecorrido(vehiculo.id(), ahora.minusMinutes(5), ahora, 100)
                                .map(p -> p.speedKmh().intValue()))
                .expectNext(10, 20, 30)
                .verifyComplete();
    }

    @Test
    void detectaLaLecturaDetenida() {
        Position parado = posiciones.save(lectura(vehiculo, ahora, "0.4")).block();

        assertThat(parado.detenido()).isTrue();
        assertThat(lectura(vehiculo, ahora, "15.0").detenido()).isFalse();
    }

    @Test
    void daLaUltimaPosicionDeCadaVehiculoParaReconstruirRedis() {
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(5), "10.0")).block();
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(1), "40.0")).block();
        posiciones.save(lectura(otroVehiculo, ahora.minusMinutes(2), "25.0")).block();

        StepVerifier.create(
                        posiciones.findUltimaPorVehiculo().map(p -> p.speedKmh().intValue()).sort())
                .expectNext(25, 40)
                .verifyComplete();

        StepVerifier.create(
                        posiciones
                                .findFirstByVehicleIdOrderByTsDesc(vehiculo.id())
                                .map(p -> p.speedKmh().intValue()))
                .expectNext(40)
                .verifyComplete();
    }

    @Test
    void laReconstruccionNoTraeVehiculosDeBaja() {
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(1), "40.0")).block();
        posiciones.save(lectura(otroVehiculo, ahora.minusMinutes(2), "25.0")).block();
        vehiculos.save(VehicleRows.conEstado(otroVehiculo, VehicleStatus.DECOMMISSIONED)).block();

        StepVerifier.create(posiciones.findUltimaPorVehiculo().map(Position::vehicleId))
                .expectNext(vehiculo.id())
                .verifyComplete();
    }

    @Test
    void paginaPorCursorSinUsarOffset() {
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(3), "10.0")).block();
        Position segunda =
                posiciones.save(lectura(vehiculo, ahora.minusMinutes(2), "20.0")).block();
        posiciones.save(lectura(vehiculo, ahora.minusMinutes(1), "30.0")).block();

        StepVerifier.create(
                        posiciones
                                .findDespuesDe(vehiculo.id(), segunda.ts(), segunda.id(), 10)
                                .map(p -> p.speedKmh().intValue()))
                .expectNext(30)
                .verifyComplete();
    }
}
