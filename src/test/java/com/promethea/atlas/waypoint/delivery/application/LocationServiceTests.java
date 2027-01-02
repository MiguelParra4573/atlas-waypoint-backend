package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.LocationInUseException;
import com.promethea.atlas.waypoint.delivery.domain.LocationNotFoundException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class LocationServiceTests {

    private static final BigDecimal LAT = new BigDecimal("4.750000");
    private static final BigDecimal LON = new BigDecimal("-74.050000");

    private final UUID puntoId = UUID.randomUUID();
    private final Location punto = new Location(puntoId, "Bodega norte", LAT, LON, 150, true, true);

    private LocationStore puntos;
    private LocationService service;

    @BeforeEach
    void setUp() {
        puntos = mock(LocationStore.class);
        service = new LocationService(puntos);

        when(puntos.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(puntos.buscarPorId(puntoId)).thenReturn(Mono.just(punto));
        when(puntos.estaReferenciado(puntoId)).thenReturn(Mono.just(false));
        when(puntos.borrar(puntoId)).thenReturn(Mono.empty());
    }

    @Test
    void crearSinRadioUsa100() {
        StepVerifier.create(service.crear("Bodega norte", LAT, LON, null))
                .assertNext(
                        guardado -> {
                            assertThat(guardado.radiusM()).isEqualTo(100);
                            assertThat(guardado.active()).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void borrarReferenciadoFallaConConflictoSinBorrar() {
        when(puntos.estaReferenciado(puntoId)).thenReturn(Mono.just(true));

        StepVerifier.create(service.borrar(puntoId))
                .expectError(LocationInUseException.class)
                .verify();

        verify(puntos, never()).borrar(any());
    }

    @Test
    void borrarInexistenteFalla() {
        UUID otro = UUID.randomUUID();
        when(puntos.buscarPorId(otro)).thenReturn(Mono.empty());

        StepVerifier.create(service.borrar(otro))
                .expectError(LocationNotFoundException.class)
                .verify();

        verify(puntos, never()).borrar(any());
    }

    @Test
    void desactivarDejaElPuntoInactivo() {
        StepVerifier.create(service.desactivar(puntoId))
                .assertNext(guardado -> assertThat(guardado.active()).isFalse())
                .verifyComplete();

        verify(puntos).guardar(any());
    }
}
