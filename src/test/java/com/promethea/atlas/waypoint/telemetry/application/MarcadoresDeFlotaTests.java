package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.alert.application.LimiteVigente;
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
    private final LimiteVigente limites = mock(LimiteVigente.class);
    private final MarcadoresDeFlota servicio =
            new MarcadoresDeFlota(snapshot, identidades, new LimitesDePosiciones(limites));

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
    void cadaPosicionLlevaPlacaEstadoYLimite() {
        UUID conocido = UUID.randomUUID();
        UUID borrado = UUID.randomUUID();
        UltimaPosicion a = posicion(conocido);
        UltimaPosicion b = posicion(borrado);
        LimiteEnPunto centro = new LimiteEnPunto(30, "Centro", true);
        LimiteEnPunto general = new LimiteEnPunto(90, null, false);
        when(limites.en(conocido, 4.71, -74.07)).thenReturn(Mono.just(centro));
        when(limites.en(borrado, 4.71, -74.07)).thenReturn(Mono.just(general));
        when(snapshot.snapshot()).thenReturn(Mono.just(List.of(a, b)));
        when(identidades.todas())
                .thenReturn(Flux.just(new IdentidadDeVehiculo(conocido, "SIM-001", "ACTIVE")));

        StepVerifier.create(servicio.marcadores())
                .assertNext(
                        lista ->
                                assertThat(lista)
                                        .containsExactly(
                                                new MarcadorDeFlota(a, "SIM-001", "ACTIVE", centro),
                                                new MarcadorDeFlota(b, null, null, general)))
                .verifyComplete();
    }
}
