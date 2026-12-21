package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRepository;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.VehicleRows;
import com.promethea.atlas.waypoint.telemetry.domain.Position;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
class LoteDePosicionesTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-15T10:00:00Z");

    @Autowired LoteDePosiciones lote;

    @Autowired PositionRepository posiciones;

    @Autowired VehicleRepository vehiculos;

    @Autowired DatabaseCleaner limpiador;

    UUID vehiculo;

    @BeforeEach
    void preparar() {
        limpiador.limpiar();
        vehiculo =
                Objects.requireNonNull(
                        Objects.requireNonNull(
                                        vehiculos
                                                .save(VehicleRows.nueva("LOT001", "TRUCK", 5000))
                                                .block())
                                .id());
    }

    private Position posicion(int segundos) {
        return Position.deTelemetria(
                vehiculo,
                INICIO.plusSeconds(segundos),
                new BigDecimal("-12.05"),
                new BigDecimal("-77.04"),
                null,
                null);
    }

    @Test
    void guardaYDevuelveTrue() {
        StepVerifier.create(lote.guardar(posicion(0))).expectNext(true).verifyComplete();

        StepVerifier.create(posiciones.count()).expectNext(1L).verifyComplete();
    }

    @Test
    void conMasDeSeisDecimalesSigueSiendoNueva() {
        Position conNanos =
                Position.deTelemetria(
                        vehiculo,
                        OffsetDateTime.parse("2026-12-15T10:00:00.1234567Z"),
                        new BigDecimal("-12.05"),
                        new BigDecimal("-77.04"),
                        null,
                        null);

        StepVerifier.create(lote.guardar(conNanos)).expectNext(true).verifyComplete();
        StepVerifier.create(lote.guardar(conNanos)).expectNext(false).verifyComplete();
    }

    @Test
    void laMismaLecturaDosVecesQuedaUnaFila() {
        StepVerifier.create(lote.guardar(posicion(0))).expectNext(true).verifyComplete();
        StepVerifier.create(lote.guardar(posicion(0))).expectNext(false).verifyComplete();

        StepVerifier.create(posiciones.count()).expectNext(1L).verifyComplete();
    }

    @Test
    void unDuplicadoDentroDelLoteNoLoRompe() {
        Mono<List<Boolean>> tres =
                Mono.zip(
                                lote.guardar(posicion(0)),
                                lote.guardar(posicion(1)),
                                lote.guardar(posicion(0)))
                        .map(t -> List.of(t.getT1(), t.getT2(), t.getT3()));

        StepVerifier.create(tres)
                .assertNext(
                        resultados -> {
                            assertThat(resultados).filteredOn(nueva -> nueva).hasSize(2);
                            assertThat(resultados).filteredOn(nueva -> !nueva).hasSize(1);
                        })
                .verifyComplete();
        StepVerifier.create(posiciones.count()).expectNext(2L).verifyComplete();
    }

    @Test
    void muchasPosicionesSeEscribenEnVariosLotes() {
        Mono<List<Boolean>> todas =
                Flux.range(0, 1200).flatMap(i -> lote.guardar(posicion(i)), 1200).collectList();

        StepVerifier.create(todas)
                .assertNext(resultados -> assertThat(resultados).hasSize(1200).containsOnly(true))
                .expectComplete()
                .verify(Duration.ofSeconds(30));
        StepVerifier.create(posiciones.count()).expectNext(1200L).verifyComplete();
    }
}
