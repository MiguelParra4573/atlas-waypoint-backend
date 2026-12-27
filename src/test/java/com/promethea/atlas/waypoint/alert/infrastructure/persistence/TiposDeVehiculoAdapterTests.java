package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.fleet.application.ConsultaDeTiposDeVehiculo;
import java.time.Clock;
import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class TiposDeVehiculoAdapterTests {

    private final ConsultaDeTiposDeVehiculo consulta = mock(ConsultaDeTiposDeVehiculo.class);
    private final AtomicReference<Instant> ahora =
            new AtomicReference<>(Instant.parse("2026-12-15T10:00:00Z"));
    private final Clock reloj = mock(Clock.class);
    private final TiposDeVehiculoAdapter adaptador = new TiposDeVehiculoAdapter(consulta, reloj);
    private final UUID vehiculo = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(reloj.instant()).thenAnswer(inv -> ahora.get());
        when(consulta.delVehiculo(vehiculo)).thenReturn(Mono.just("CAR"));
    }

    private void pasan(long segundos) {
        ahora.set(ahora.get().plusSeconds(segundos));
    }

    private void leer(String esperado) {
        StepVerifier.create(adaptador.delVehiculo(vehiculo)).expectNext(esperado).verifyComplete();
    }

    @Test
    void dentroDeLaVigenciaNoVuelveAConsultar() {
        leer("CAR");
        pasan(5);
        leer("CAR");

        verify(consulta, times(1)).delVehiculo(vehiculo);
    }

    @Test
    void alVencerVuelveAConsultar() {
        leer("CAR");
        pasan(11);
        when(consulta.delVehiculo(vehiculo)).thenReturn(Mono.just("VAN"));

        leer("VAN");
    }

    @Test
    void conLaBaseCaidaValeElUltimoLeido() {
        leer("CAR");
        pasan(11);
        when(consulta.delVehiculo(vehiculo))
                .thenReturn(Mono.error(new IllegalStateException("base")));

        leer("CAR");
    }

    @Test
    void sinLecturaPreviaElFalloSale() {
        when(consulta.delVehiculo(vehiculo))
                .thenReturn(Mono.error(new IllegalStateException("base")));

        StepVerifier.create(adaptador.delVehiculo(vehiculo))
                .expectError(IllegalStateException.class)
                .verify();
    }
}
