package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.PlateTakenException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class VehicleServiceFiltrosYPlacaTests {

    private final UUID id = UUID.randomUUID();
    private VehicleStore store;
    private VehicleService service;

    @BeforeEach
    void setUp() {
        store = mock(VehicleStore.class);
        VehicleTypeStore tipos = mock(VehicleTypeStore.class);
        when(tipos.buscar(any()))
                .thenAnswer(inv -> Mono.just(VehicleType.nuevo("VAN", "Furgoneta")));
        GpsDeviceStore dispositivos = mock(GpsDeviceStore.class);
        when(dispositivos.liberarDeVehiculo(any())).thenReturn(Mono.empty());
        service =
                new VehicleService(
                        store,
                        mock(OngoingDeliveries.class),
                        tipos,
                        dispositivos,
                        mock(AlertasDeBaja.class),
                        Clock.systemUTC());
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC-123",
                                        "VAN",
                                        500,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
    }

    @Test
    void crearGuardaLaPlacaEnMayusculas() {
        when(store.existePlaca("PBA-1234")).thenReturn(Mono.just(false));

        StepVerifier.create(service.crear(" pba-1234", "VAN", 100))
                .assertNext(v -> assertThat(v.plate()).isEqualTo("PBA-1234"))
                .verifyComplete();
    }

    @Test
    void editarCambiaLaPlacaSiNadieMasLaTiene() {
        when(store.existePlacaDeOtro("GAA-4321", id)).thenReturn(Mono.just(false));

        StepVerifier.create(service.editar(id, "gaa-4321", "VAN", 500))
                .assertNext(v -> assertThat(v.plate()).isEqualTo("GAA-4321"))
                .verifyComplete();
    }

    @Test
    void editarConLaPlacaDeOtroFallaConConflictoSinGuardar() {
        when(store.existePlacaDeOtro("GAA-4321", id)).thenReturn(Mono.just(true));

        StepVerifier.create(service.editar(id, "GAA-4321", "VAN", 500))
                .expectError(PlateTakenException.class)
                .verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void editarConLaMismaPlacaOSinPlacaNoConsultaDuplicados() {
        StepVerifier.create(service.editar(id, "abc-123", "VAN", 500))
                .assertNext(v -> assertThat(v.plate()).isEqualTo("ABC-123"))
                .verifyComplete();
        StepVerifier.create(service.editar(id, null, "VAN", 500))
                .assertNext(v -> assertThat(v.plate()).isEqualTo("ABC-123"))
                .verifyComplete();

        verify(store, never()).existePlacaDeOtro(any(), any());
    }

    @Test
    void listarNormalizaElTrozoDePlacaYBlancoEsSinFiltro() {
        when(store.listar(any(), any())).thenReturn(Flux.empty());
        when(store.contar(any())).thenReturn(Mono.just(0L));

        StepVerifier.create(service.listar(VehicleStatus.IDLE, " ab ", new PageParams(0, 10)))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(service.listar(null, "   ", new PageParams(0, 10)))
                .expectNextCount(1)
                .verifyComplete();

        ArgumentCaptor<FiltroDeVehiculos> filtros =
                ArgumentCaptor.forClass(FiltroDeVehiculos.class);
        verify(store, times(2)).listar(filtros.capture(), any());
        assertThat(filtros.getAllValues())
                .extracting(FiltroDeVehiculos::status, FiltroDeVehiculos::placa)
                .containsExactly(tuple(VehicleStatus.IDLE, "AB"), tuple(null, null));
    }
}
