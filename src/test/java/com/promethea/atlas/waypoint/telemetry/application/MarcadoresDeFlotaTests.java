package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El snapshot del mapa une cada posición con la placa y el estado de su vehículo. */
class MarcadoresDeFlotaTests {

    private final SnapshotDeFlota snapshot = mock(SnapshotDeFlota.class);
    private final IdentidadesDeVehiculos identidades = mock(IdentidadesDeVehiculos.class);
    private final MarcadoresDeFlota servicio = new MarcadoresDeFlota(snapshot, identidades);

    private static UltimaPosicion posicion(UUID vehiculo) {
        return new UltimaPosicion(
                vehiculo,
                OffsetDateTime.parse("2026-12-21T10:00:00Z"),
                new BigDecimal("4.71"),
                new BigDecimal("-74.07"),
                new BigDecimal("40.0"),
                (short) 90);
    }

    @Test
    void cadaPosicionLlevaPlacaYEstado() {
        UUID conocido = UUID.randomUUID();
        UUID borrado = UUID.randomUUID();
        UltimaPosicion a = posicion(conocido);
        UltimaPosicion b = posicion(borrado);
        when(snapshot.snapshot()).thenReturn(Mono.just(List.of(a, b)));
        when(identidades.todas())
                .thenReturn(Flux.just(new IdentidadDeVehiculo(conocido, "SIM-001", "ACTIVE")));

        StepVerifier.create(servicio.marcadores())
                .assertNext(
                        lista ->
                                assertThat(lista)
                                        .containsExactly(
                                                new MarcadorDeFlota(a, "SIM-001", "ACTIVE"),
                                                new MarcadorDeFlota(b, null, null)))
                .verifyComplete();
    }
}
