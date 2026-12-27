package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.common.PagedResult;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.InvalidVehicleTransitionException;
import com.promethea.atlas.waypoint.fleet.domain.InvalidVehicleTypeException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleInUseException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.domain.VehicleType;
import java.time.Clock;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.InOrder;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class VehicleServiceTests {

    private VehicleStore store;
    private OngoingDeliveries entregas;
    private VehicleTypeStore tipos;
    private GpsDeviceStore dispositivos;
    private AlertasDeBaja alertas;
    private VehicleService service;

    @BeforeEach
    void setUp() {
        store = mock(VehicleStore.class);
        entregas = mock(OngoingDeliveries.class);
        tipos = mock(VehicleTypeStore.class);
        when(tipos.buscar(any()))
                .thenAnswer(inv -> Mono.just(VehicleType.nuevo("VAN", "Furgoneta")));
        dispositivos = mock(GpsDeviceStore.class);
        when(dispositivos.liberarDeVehiculo(any())).thenReturn(Mono.empty());
        alertas = mock(AlertasDeBaja.class);
        when(alertas.cerrar(any())).thenReturn(Mono.empty());
        service =
                new VehicleService(
                        store, entregas, tipos, dispositivos, alertas, Clock.systemUTC());
    }

    @Test
    void crearDejaElVehiculoEnIdle() {
        when(store.existePlaca("ABC123")).thenReturn(Mono.just(false));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        Mono<Vehicle> resultado = service.crear("ABC123", "camioneta", 1000);
        StepVerifier.create(resultado)
                .assertNext(v -> assertThat(v.status()).isEqualTo(VehicleStatus.IDLE))
                .verifyComplete();
    }

    @Test
    void crearConPlacaRepetidaFallaSinGuardar() {
        when(store.existePlaca("ABC123")).thenReturn(Mono.just(true));

        Mono<Vehicle> resultado = service.crear("ABC123", "camioneta", 1000);
        StepVerifier.create(resultado).expectError(DuplicatePlateException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void editarUnVehiculoInexistenteFalla() {
        when(store.buscarPorId(any())).thenReturn(Mono.empty());
        Mono<Vehicle> resultado = service.editar(UUID.randomUUID(), "camioneta", 1000);

        StepVerifier.create(resultado).expectError(VehicleNotFoundException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void editarConservaLaPlaca() {
        UUID id = UUID.randomUUID();
        String plate = "ABC123";
        String oldType = "camioneta";
        String newType = "camioneta grande";

        when(store.buscarPorId(any()))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        plate,
                                        oldType,
                                        1000,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        Mono<Vehicle> resultado = service.editar(id, newType, 1000);

        StepVerifier.create(resultado)
                .assertNext(
                        v -> {
                            assertThat(v.plate()).isEqualTo(plate);
                            assertThat(v.type()).isEqualTo(newType);
                        })
                .verifyComplete();
    }

    @Test
    void noSePuedeLlevarAActivePorEstaRuta() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(Mono.just(Vehicle.nuevo("ABC123", "camioneta", 1000)));

        Mono<Vehicle> resultado = service.cambiarEstado(id, VehicleStatus.ACTIVE);

        StepVerifier.create(resultado)
                .expectError(InvalidVehicleTransitionException.class)
                .verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void pasarDeActivoAMantenimientoConEntregasEnTransitoFalla() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        1000,
                                        VehicleStatus.ACTIVE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(true));

        Mono<Vehicle> resultado = service.cambiarEstado(id, VehicleStatus.MAINTENANCE);
        StepVerifier.create(resultado).expectError(VehicleInUseException.class).verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void retirarConEntregasEnTransitoFallaSinGuardar() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        1000,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(true));

        Mono<Vehicle> resultado = service.retirar(id);
        StepVerifier.create(resultado).expectError(VehicleInUseException.class).verify();

        verify(store, never()).guardar(any());
        verify(alertas, never()).cerrar(any());
    }

    @Test
    void retirarSinEntregasDejaDecommissioned() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        1000,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(false));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        Mono<Vehicle> resultado = service.retirar(id);
        StepVerifier.create(resultado)
                .assertNext(v -> assertThat(v.status()).isEqualTo(VehicleStatus.DECOMMISSIONED))
                .verifyComplete();
    }

    @Test
    void listarCombinaPaginaYTotal() {

        Vehicle vehicle1 = Vehicle.nuevo("ABC123", "camioneta", 1000);
        Vehicle vehicle2 = Vehicle.nuevo("DEF456", "camioneta", 1000);
        when(store.listar(any(), any())).thenReturn(Flux.just(vehicle1, vehicle2));
        when(store.contar(any())).thenReturn(Mono.just(2L));

        Mono<PagedResult<Vehicle>> lista = service.listar(new PageParams(0, 500));

        StepVerifier.create(lista)
                .assertNext(
                        pagedResult -> {
                            assertThat(pagedResult.items()).hasSize(2);
                            assertThat(pagedResult.total()).isEqualTo(2L);
                            assertThat(pagedResult.size()).isEqualTo(200);
                        })
                .verifyComplete();
    }

    @Test
    void disponibilidadDeVehiculoEnMantenimiento() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "camioneta",
                                        500,
                                        VehicleStatus.MAINTENANCE,
                                        AuditInfo.vacia())));

        StepVerifier.create(service.disponibilidad(id))
                .assertNext(
                        disponibilidad -> {
                            assertThat(disponibilidad.recibeEntregas()).isFalse();
                            assertThat(disponibilidad.capacityKg()).isEqualTo(500);
                        })
                .verifyComplete();
    }

    @Test
    void disponibilidadDeVehiculoInexistenteTerminaVacia() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.disponibilidad(id)).verifyComplete();
    }

    @Test
    void crearConTipoFueraDelCatalogoFallaSinGuardar() {
        when(tipos.buscar("XX")).thenReturn(Mono.empty());

        StepVerifier.create(service.crear("ABC123", "XX", 1000))
                .expectError(InvalidVehicleTypeException.class)
                .verify();

        verify(store, never()).guardar(any());
    }

    @Test
    void crearConTipoDeBajaFalla() {
        when(tipos.buscar("OLD"))
                .thenReturn(Mono.just(VehicleType.nuevo("OLD", "Viejo").conActividad(false)));

        StepVerifier.create(service.crear("ABC123", "OLD", 1000))
                .expectError(InvalidVehicleTypeException.class)
                .verify();
    }

    @Test
    void editarConservaUnTipoDadoDeBajaSiNoCambia() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "OLD",
                                        100,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.editar(id, "OLD", 200))
                .assertNext(v -> assertThat(v.capacityKg()).isEqualTo(200))
                .verifyComplete();

        verify(tipos, never()).buscar("OLD");
    }

    @Test
    void retirarLiberaElDispositivo() {
        UUID id = UUID.randomUUID();
        when(store.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                Vehicle.reconstituir(
                                        id,
                                        "ABC123",
                                        "VAN",
                                        100,
                                        VehicleStatus.IDLE,
                                        AuditInfo.vacia())));
        when(entregas.tieneEntregasEnTransito(id)).thenReturn(Mono.just(false));
        when(store.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));

        StepVerifier.create(service.retirar(id)).expectNextCount(1).verifyComplete();

        verify(dispositivos).liberarDeVehiculo(id);
        // El vehículo se guarda antes: ese UPDATE frena a quien esté creando una alerta.
        InOrder orden = inOrder(store, alertas);
        orden.verify(store).guardar(any());
        orden.verify(alertas).cerrar(id);
    }
}
