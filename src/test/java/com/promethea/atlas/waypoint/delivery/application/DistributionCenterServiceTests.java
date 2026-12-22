package com.promethea.atlas.waypoint.delivery.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenterNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.DuplicateNameException;
import java.math.BigDecimal;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DistributionCenterServiceTests {

    private final BigDecimal lat = new BigDecimal("-0.180000");
    private final BigDecimal lon = new BigDecimal("-78.470000");
    private DistributionCenterStore centros;
    private DistributionCenterService service;

    @BeforeEach
    void setUp() {
        centros = mock(DistributionCenterStore.class);
        service = new DistributionCenterService(centros);
        when(centros.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void crearRecortaElNombreYDejaNuloUnaDireccionEnBlanco() {
        when(centros.existeNombre("Quito norte", null)).thenReturn(Mono.just(false));

        StepVerifier.create(service.crear("  Quito norte ", lat, lon, "   "))
                .assertNext(
                        centro -> {
                            org.assertj.core.api.Assertions.assertThat(centro.name())
                                    .isEqualTo("Quito norte");
                            org.assertj.core.api.Assertions.assertThat(centro.address()).isNull();
                            org.assertj.core.api.Assertions.assertThat(centro.active()).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void nombreRepetidoFallaSinGuardar() {
        when(centros.existeNombre("Quito norte", null)).thenReturn(Mono.just(true));

        StepVerifier.create(service.crear("Quito norte", lat, lon, null))
                .expectError(DuplicateNameException.class)
                .verify();
        verify(centros, never()).guardar(any());
    }

    @Test
    void editarUnCentroInexistenteDa404() {
        UUID id = UUID.randomUUID();
        when(centros.buscarPorId(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.editar(id, "X", lat, lon, null))
                .expectError(DistributionCenterNotFoundException.class)
                .verify();
    }

    @Test
    void darDeBajaDosVecesGuardaUnaSolaVez() {
        UUID id = UUID.randomUUID();
        var activo = DistributionCenter.nuevo("Q", lat, lon, null);
        var inactivo = activo.conActivo(false);
        when(centros.buscarPorId(id)).thenReturn(Mono.just(activo)).thenReturn(Mono.just(inactivo));

        StepVerifier.create(service.cambiarActivo(id, false)).expectNextCount(1).verifyComplete();
        StepVerifier.create(service.cambiarActivo(id, false)).expectNextCount(1).verifyComplete();

        verify(centros, org.mockito.Mockito.times(1)).guardar(any());
    }
}
