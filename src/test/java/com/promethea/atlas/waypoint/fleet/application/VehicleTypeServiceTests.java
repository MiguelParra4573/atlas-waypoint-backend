package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import com.promethea.atlas.waypoint.fleet.domain.VehicleTypeInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleTypeNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class VehicleTypeServiceTests {

    private VehicleTypeStore tipos;
    private VehicleStore vehiculos;
    private VehicleTypeService service;

    @BeforeEach
    void setUp() {
        tipos = mock(VehicleTypeStore.class);
        vehiculos = mock(VehicleStore.class);
        service = new VehicleTypeService(tipos, vehiculos);
        when(tipos.actualizar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void crearGuardaUnTipoActivo() {
        when(tipos.crear(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.crear("BUS", "Bus"))
                .assertNext(
                        t -> {
                            assertThat(t.code()).isEqualTo("BUS");
                            assertThat(t.active()).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void editarUnTipoInexistenteEs404() {
        when(tipos.buscar("NADA")).thenReturn(Mono.empty());

        StepVerifier.create(service.editar("NADA", "Nada"))
                .expectError(VehicleTypeNotFoundException.class)
                .verify();
    }

    @Test
    void editarCambiaSoloElNombre() {
        when(tipos.buscar("BUS")).thenReturn(Mono.just(VehicleType.nuevo("BUS", "Bus")));

        StepVerifier.create(service.editar("BUS", "Autobús"))
                .assertNext(
                        t -> {
                            assertThat(t.code()).isEqualTo("BUS");
                            assertThat(t.name()).isEqualTo("Autobús");
                        })
                .verifyComplete();
    }

    @Test
    void darDeBajaUnTipoEnUsoEs409() {
        when(tipos.buscar("BUS")).thenReturn(Mono.just(VehicleType.nuevo("BUS", "Bus")));
        when(vehiculos.existenNoRetiradosDeTipo("BUS")).thenReturn(Mono.just(true));

        StepVerifier.create(service.cambiarActividad("BUS", false))
                .expectError(VehicleTypeInUseException.class)
                .verify();

        verify(tipos, never()).actualizar(any());
    }

    @Test
    void darDeBajaUnTipoSinUsoLoDesactiva() {
        when(tipos.buscar("BUS")).thenReturn(Mono.just(VehicleType.nuevo("BUS", "Bus")));
        when(vehiculos.existenNoRetiradosDeTipo("BUS")).thenReturn(Mono.just(false));

        StepVerifier.create(service.cambiarActividad("BUS", false))
                .assertNext(t -> assertThat(t.active()).isFalse())
                .verifyComplete();
    }

    @Test
    void cambiarActividadEsIdempotente() {
        when(tipos.buscar("BUS")).thenReturn(Mono.just(VehicleType.nuevo("BUS", "Bus")));

        StepVerifier.create(service.cambiarActividad("BUS", true))
                .assertNext(t -> assertThat(t.active()).isTrue())
                .verifyComplete();

        verify(tipos, never()).actualizar(any());
    }

    @Test
    void reactivarNoConsultaElUso() {
        when(tipos.buscar("BUS"))
                .thenReturn(Mono.just(VehicleType.nuevo("BUS", "Bus").conActividad(false)));

        StepVerifier.create(service.cambiarActividad("BUS", true))
                .assertNext(t -> assertThat(t.active()).isTrue())
                .verifyComplete();

        verify(vehiculos, never()).existenNoRetiradosDeTipo(any());
    }

    @Test
    void listarArmaLaPagina() {
        when(tipos.listar(new PageParams(0, 10), true))
                .thenReturn(Flux.just(VehicleType.nuevo("BUS", "Bus")));
        when(tipos.contar(true)).thenReturn(Mono.just(1L));

        StepVerifier.create(service.listar(new PageParams(0, 10), true))
                .assertNext(p -> assertThat(p.total()).isEqualTo(1L))
                .verifyComplete();
    }
}
