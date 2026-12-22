package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.fleet.domain.Driver;
import com.promethea.atlas.waypoint.fleet.domain.DriverAssignment;
import com.promethea.atlas.waypoint.fleet.domain.DriverNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.NoActiveAssignmentException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotOperationalException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class DriverAssignmentServiceTests {

    private static final Instant AHORA = Instant.parse("2026-12-05T10:00:00Z");
    private static final OffsetDateTime INSTANTE_RELOJ = AHORA.atOffset(ZoneOffset.UTC);
    private static final OffsetDateTime AYER = INSTANTE_RELOJ.minusDays(1);

    private final UUID conductorId = UUID.randomUUID();
    private final UUID vehiculoId = UUID.randomUUID();

    private DriverStore conductores;
    private VehicleStore vehiculos;
    private DriverAssignmentStore asignaciones;
    private DriverAssignmentService service;

    @BeforeEach
    void setUp() {
        conductores = mock(DriverStore.class);
        vehiculos = mock(VehicleStore.class);
        asignaciones = mock(DriverAssignmentStore.class);
        service =
                new DriverAssignmentService(
                        conductores, vehiculos, asignaciones, Clock.fixed(AHORA, ZoneOffset.UTC));

        when(conductores.buscarPorId(conductorId))
                .thenReturn(Mono.just(new Driver(conductorId, "Ana", null, null, true)));
        when(vehiculos.buscarPorId(vehiculoId))
                .thenReturn(Mono.just(vehiculo(vehiculoId, VehicleStatus.IDLE)));
        when(asignaciones.vigenteDelConductor(any())).thenReturn(Mono.empty());
        when(asignaciones.vigenteDelVehiculo(any())).thenReturn(Mono.empty());
        when(asignaciones.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void asignarAVehiculoLibreCreaUnaVigente() {
        StepVerifier.create(service.asignar(conductorId, vehiculoId, AYER))
                .assertNext(
                        a -> {
                            assertThat(a.driverId()).isEqualTo(conductorId);
                            assertThat(a.vehicleId()).isEqualTo(vehiculoId);
                            assertThat(a.startedAt()).isEqualTo(AYER);
                            assertThat(a.vigente()).isTrue();
                        })
                .verifyComplete();

        verify(asignaciones, times(1)).guardar(any());
    }

    @Test
    void asignarSinInicioUsaLaHoraDelReloj() {
        StepVerifier.create(service.asignar(conductorId, vehiculoId, null))
                .assertNext(a -> assertThat(a.startedAt()).isEqualTo(INSTANTE_RELOJ))
                .verifyComplete();
    }

    @Test
    void asignarAVehiculoOcupadoCierraLaAnterior() {
        DriverAssignment anterior =
                new DriverAssignment(UUID.randomUUID(), UUID.randomUUID(), vehiculoId, AYER, null);
        when(asignaciones.vigenteDelVehiculo(vehiculoId)).thenReturn(Mono.just(anterior));

        StepVerifier.create(service.asignar(conductorId, vehiculoId, null))
                .assertNext(a -> assertThat(a.vigente()).isTrue())
                .verifyComplete();

        List<DriverAssignment> guardadas = guardadas(2);
        assertThat(guardadas.get(0).id()).isEqualTo(anterior.id());
        assertThat(guardadas.get(0).endedAt()).isEqualTo(INSTANTE_RELOJ);
        assertThat(guardadas.get(1).driverId()).isEqualTo(conductorId);
        assertThat(guardadas.get(1).startedAt()).isEqualTo(INSTANTE_RELOJ);
    }

    @Test
    void asignarConductorOcupadoCierraSuVehiculoAnterior() {
        DriverAssignment anterior =
                new DriverAssignment(UUID.randomUUID(), conductorId, UUID.randomUUID(), AYER, null);
        when(asignaciones.vigenteDelConductor(conductorId)).thenReturn(Mono.just(anterior));

        StepVerifier.create(service.asignar(conductorId, vehiculoId, null))
                .assertNext(a -> assertThat(a.vehicleId()).isEqualTo(vehiculoId))
                .verifyComplete();

        List<DriverAssignment> guardadas = guardadas(2);
        assertThat(guardadas.get(0).id()).isEqualTo(anterior.id());
        assertThat(guardadas.get(0).endedAt()).isEqualTo(INSTANTE_RELOJ);
        assertThat(guardadas.get(1).vigente()).isTrue();
    }

    @Test
    void asignarAVehiculoRetiradoFalla() {
        when(vehiculos.buscarPorId(vehiculoId))
                .thenReturn(Mono.just(vehiculo(vehiculoId, VehicleStatus.DECOMMISSIONED)));

        StepVerifier.create(service.asignar(conductorId, vehiculoId, null))
                .expectError(VehicleNotOperationalException.class)
                .verify();

        verify(asignaciones, never()).guardar(any());
    }

    @Test
    void asignarConductorInexistenteFalla() {
        UUID inexistente = UUID.randomUUID();
        when(conductores.buscarPorId(inexistente)).thenReturn(Mono.empty());

        StepVerifier.create(service.asignar(inexistente, vehiculoId, null))
                .expectError(DriverNotFoundException.class)
                .verify();

        verify(asignaciones, never()).guardar(any());
    }

    @Test
    void liberarSinAsignacionVigenteFalla() {
        StepVerifier.create(service.liberar(conductorId, null))
                .expectError(NoActiveAssignmentException.class)
                .verify();

        verify(asignaciones, never()).guardar(any());
    }

    @Test
    void liberarCierraConLaHoraDelReloj() {
        DriverAssignment vigente =
                new DriverAssignment(UUID.randomUUID(), conductorId, vehiculoId, AYER, null);
        when(asignaciones.vigenteDelConductor(conductorId)).thenReturn(Mono.just(vigente));

        StepVerifier.create(service.liberar(conductorId, null))
                .assertNext(
                        a -> {
                            assertThat(a.id()).isEqualTo(vigente.id());
                            assertThat(a.endedAt()).isEqualTo(INSTANTE_RELOJ);
                            assertThat(a.vigente()).isFalse();
                        })
                .verifyComplete();
    }

    private static Vehicle vehiculo(UUID id, VehicleStatus estado) {
        return Vehicle.reconstituir(id, "ABC123", "TRUCK", 1000, estado, AuditInfo.vacia());
    }

    private List<DriverAssignment> guardadas(int veces) {
        ArgumentCaptor<DriverAssignment> captor = ArgumentCaptor.forClass(DriverAssignment.class);
        verify(asignaciones, times(veces)).guardar(captor.capture());
        return captor.getAllValues();
    }
}
