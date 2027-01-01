package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateGeofenceNameException;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.GeofenceNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import com.promethea.atlas.waypoint.fleet.domain.InvalidPolygonException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class GeofenceServiceTests {

    private static final List<Vertex> TRIANGULO =
            List.of(new Vertex(0, 0), new Vertex(0, 10), new Vertex(10, 10));

    private final UUID geocercaId = UUID.randomUUID();
    private final UUID vehiculoId = UUID.randomUUID();

    private GeofenceStore geocercas;
    private VehicleStore vehiculos;
    private PolygonFormat formato;
    private final ZonasDeVehiculos zonas = mock(ZonasDeVehiculos.class);
    private GeofenceService service;

    @BeforeEach
    void setUp() {
        geocercas = mock(GeofenceStore.class);
        vehiculos = mock(VehicleStore.class);
        formato = mock(PolygonFormat.class);
        service = new GeofenceService(geocercas, vehiculos, formato, zonas);

        when(formato.escribir(any())).thenReturn("X");
        when(geocercas.existeNombre(any())).thenReturn(Mono.just(false));
        when(geocercas.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void crearConPoligonoInvalidoFallaSinGuardar() {
        List<Vertex> dosVertices = List.of(new Vertex(0, 0), new Vertex(0, 10));

        StepVerifier.create(service.crear("Centro", dosVertices, null, false))
                .expectError(InvalidPolygonException.class)
                .verify();

        verify(geocercas, never()).guardar(any());
    }

    @Test
    void crearConNombreRepetidoFallaSinGuardar() {
        when(geocercas.existeNombre("Centro")).thenReturn(Mono.just(true));

        StepVerifier.create(service.crear("Centro", TRIANGULO, null, false))
                .expectError(DuplicateGeofenceNameException.class)
                .verify();

        verify(geocercas, never()).guardar(any());
    }

    @Test
    void crearGuardaElPoligonoEscritoPorElFormato() {
        StepVerifier.create(service.crear("Centro", TRIANGULO, 50, true))
                .assertNext(
                        geocerca -> {
                            assertThat(geocerca.name()).isEqualTo("Centro");
                            assertThat(geocerca.polygon()).isEqualTo("X");
                            assertThat(geocerca.speedLimitKmh()).isEqualTo(50);
                            assertThat(geocerca.active()).isTrue();
                            assertThat(geocerca.fleetWide()).isTrue();
                        })
                .verifyComplete();
    }

    @Test
    void desactivarDosVecesNoVuelveAGuardar() {
        Geofence inactiva =
                new Geofence(
                                geocercaId,
                                "Centro",
                                "X",
                                null,
                                true,
                                null,
                                false,
                                GeofencePurpose.OTHER)
                        .conActividad(false);
        when(geocercas.buscarPorId(geocercaId)).thenReturn(Mono.just(inactiva));

        StepVerifier.create(service.desactivar(geocercaId))
                .assertNext(geocerca -> assertThat(geocerca.active()).isFalse())
                .verifyComplete();

        verify(geocercas, never()).guardar(any());
    }

    @Test
    void asignarAVehiculoInexistenteFalla() {
        when(vehiculos.buscarPorId(vehiculoId)).thenReturn(Mono.empty());
        when(geocercas.buscarPorId(geocercaId))
                .thenReturn(
                        Mono.just(
                                new Geofence(
                                        geocercaId,
                                        "Centro",
                                        "X",
                                        null,
                                        true,
                                        null,
                                        false,
                                        GeofencePurpose.OTHER)));

        StepVerifier.create(service.asignar(vehiculoId, geocercaId))
                .expectError(VehicleNotFoundException.class)
                .verify();

        verify(geocercas, never()).asignar(any(), any());
    }

    @Test
    void asignarGeocercaInexistenteFalla() {
        when(vehiculos.buscarPorId(vehiculoId)).thenReturn(Mono.just(vehiculo()));
        when(geocercas.buscarPorId(geocercaId)).thenReturn(Mono.empty());

        StepVerifier.create(service.asignar(vehiculoId, geocercaId))
                .expectError(GeofenceNotFoundException.class)
                .verify();

        verify(geocercas, never()).asignar(any(), any());
    }

    @Test
    void editarGeocercaInexistenteFalla() {
        when(geocercas.buscarPorId(geocercaId)).thenReturn(Mono.empty());

        StepVerifier.create(service.editar(geocercaId, TRIANGULO, 30))
                .expectError(GeofenceNotFoundException.class)
                .verify();

        verify(geocercas, never()).guardar(any());
    }

    private Vehicle vehiculo() {
        return Vehicle.reconstituir(
                vehiculoId, "ABC123", "TRUCK", 1000, VehicleStatus.IDLE, AuditInfo.vacia());
    }
}
