package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.delivery.domain.CargoExceedsCapacityException;
import com.promethea.atlas.waypoint.delivery.domain.Delivery;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryNotAssignableException;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.InvalidDeliveryLocationException;
import com.promethea.atlas.waypoint.delivery.domain.Location;
import com.promethea.atlas.waypoint.delivery.domain.VehicleNotAvailableException;
import com.promethea.atlas.waypoint.fleet.application.VehicleAvailability;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DeliveryServiceTests {

    private static final OffsetDateTime INICIO = OffsetDateTime.parse("2026-12-12T08:00:00Z");
    private static final OffsetDateTime FIN = INICIO.plusHours(2);

    private final UUID origen = UUID.randomUUID();
    private final UUID destino = UUID.randomUUID();
    private final UUID entregaId = UUID.randomUUID();
    private final UUID vehiculoId = UUID.randomUUID();
    private final Location punto =
            Location.nueva(
                    "Bodega norte", new BigDecimal("4.750000"), new BigDecimal("-74.050000"), 150);

    private DeliveryStore entregas;
    private LocationStore puntos;
    private FleetVehicles vehiculos;
    private DeliveryService service;

    @BeforeEach
    void setUp() {
        entregas = mock(DeliveryStore.class);
        puntos = mock(LocationStore.class);
        vehiculos = mock(FleetVehicles.class);
        service =
                new DeliveryService(
                        entregas,
                        puntos,
                        vehiculos,
                        mock(DistributionCenterStore.class),
                        mock(DeliveryWindowTemplateStore.class));

        when(puntos.buscarPorId(any())).thenReturn(Mono.just(punto));
        when(entregas.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void crearDejaLaEntregaPendienteYSinVehiculo() {
        StepVerifier.create(service.crear(origen, destino, INICIO, FIN, 300))
                .assertNext(
                        entrega -> {
                            assertThat(entrega.status()).isEqualTo(DeliveryStatus.PENDING);
                            assertThat(entrega.vehicleId()).isNull();
                            assertThat(entrega.cargoKg()).isEqualTo(300);
                        })
                .verifyComplete();
    }

    @Test
    void crearConDestinoInexistenteFallaSinGuardar() {
        when(puntos.buscarPorId(destino)).thenReturn(Mono.empty());

        verificaDestinoRechazado();
    }

    @Test
    void crearConDestinoDesactivadoFallaSinGuardar() {
        when(puntos.buscarPorId(destino)).thenReturn(Mono.just(punto.desactivada()));

        verificaDestinoRechazado();
    }

    @Test
    void asignarVehiculoEnMantenimientoFallaSinGuardar() {
        existeLaEntrega(nueva());
        existeElVehiculo(false, 1000);

        StepVerifier.create(service.asignar(entregaId, vehiculoId))
                .expectError(VehicleNotAvailableException.class)
                .verify();

        verify(entregas, never()).guardar(any());
    }

    @Test
    void asignarConCargaMayorALaCapacidadFalla() {
        existeLaEntrega(nueva().conCarga(1500));
        existeElVehiculo(true, 1000);

        StepVerifier.create(service.asignar(entregaId, vehiculoId))
                .expectError(CargoExceedsCapacityException.class)
                .verify();

        verify(entregas, never()).guardar(any());
    }

    @Test
    void asignarConCargaIgualALaCapacidadPasa() {
        existeLaEntrega(nueva().conCarga(1000));
        existeElVehiculo(true, 1000);

        verificaAsignada();
    }

    @Test
    void asignarAVehiculoSinCapacidadDeclaradaPasa() {
        existeLaEntrega(nueva().conCarga(1500));
        existeElVehiculo(true, null);

        verificaAsignada();
    }

    @Test
    void asignarEntregaEntregadaFalla() {
        existeLaEntrega(nueva().entregada(FIN));

        StepVerifier.create(service.asignar(entregaId, vehiculoId))
                .expectError(DeliveryNotAssignableException.class)
                .verify();

        verify(vehiculos, never()).buscar(any());
    }

    @Test
    void asignarElMismoVehiculoNoVuelveAGuardar() {
        existeLaEntrega(nueva().asignadaA(vehiculoId));

        verificaAsignada();

        verify(entregas, never()).guardar(any());
    }

    @Test
    void asignarNoCambiaElEstado() {
        existeLaEntrega(nueva());
        existeElVehiculo(true, 1000);

        StepVerifier.create(service.asignar(entregaId, vehiculoId))
                .assertNext(
                        entrega -> assertThat(entrega.status()).isEqualTo(DeliveryStatus.PENDING))
                .verifyComplete();
    }

    private Delivery nueva() {
        return Delivery.nueva(origen, destino, INICIO, FIN);
    }

    private void existeLaEntrega(Delivery entrega) {
        when(entregas.buscarPorId(entregaId)).thenReturn(Mono.just(entrega));
    }

    private void existeElVehiculo(boolean recibeEntregas, @Nullable Integer capacidad) {
        when(vehiculos.buscar(vehiculoId))
                .thenReturn(
                        Mono.just(new VehicleAvailability(vehiculoId, recibeEntregas, capacidad)));
    }

    private void verificaAsignada() {
        StepVerifier.create(service.asignar(entregaId, vehiculoId))
                .assertNext(entrega -> assertThat(entrega.vehicleId()).isEqualTo(vehiculoId))
                .verifyComplete();
    }

    private void verificaDestinoRechazado() {
        StepVerifier.create(service.crear(origen, destino, INICIO, FIN, 300))
                .expectErrorSatisfies(
                        error ->
                                assertThat(error)
                                        .isInstanceOfSatisfying(
                                                InvalidDeliveryLocationException.class,
                                                e ->
                                                        assertThat(e.campo())
                                                                .contains("destinationLocationId")))
                .verify();

        verify(entregas, never()).guardar(any());
    }
}
