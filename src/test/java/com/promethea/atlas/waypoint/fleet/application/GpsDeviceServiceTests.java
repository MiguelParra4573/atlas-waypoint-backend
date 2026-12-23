package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.argThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.common.seguridad.TokenDeIngesta;
import com.promethea.atlas.waypoint.fleet.domain.DeviceAssignedToOtherVehicleException;
import com.promethea.atlas.waypoint.fleet.domain.GpsDevice;
import com.promethea.atlas.waypoint.fleet.domain.GpsDeviceInactiveException;
import com.promethea.atlas.waypoint.fleet.domain.GpsDeviceNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleAlreadyHasDeviceException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleDecommissionedException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class GpsDeviceServiceTests {

    private static final String IMEI = "490154203237518";

    private final UUID id = UUID.randomUUID();
    private final UUID vehicleId = UUID.randomUUID();
    private GpsDeviceStore dispositivos;
    private VehicleStore vehiculos;
    private GpsDeviceService service;

    @BeforeEach
    void setUp() {
        dispositivos = mock(GpsDeviceStore.class);
        vehiculos = mock(VehicleStore.class);
        service = new GpsDeviceService(dispositivos, vehiculos);
        when(dispositivos.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    private GpsDevice dispositivo(UUID vehiculo, boolean activo) {
        return new GpsDevice(id, IMEI, "GT06", vehiculo, activo, null, null, null, null, null);
    }

    private Vehicle vehiculo(VehicleStatus estado) {
        return Vehicle.reconstituir(vehicleId, "ABC123", "VAN", 100, estado, AuditInfo.vacia());
    }

    @Test
    void registrarNormalizaElImeiYLoDejaLibreYActivo() {
        StepVerifier.create(service.registrar("4901 5420-3237518", "GT06"))
                .assertNext(
                        d -> {
                            assertThat(d.imei()).isEqualTo(IMEI);
                            assertThat(d.active()).isTrue();
                            assertThat(d.vehicleId()).isNull();
                        })
                .verifyComplete();
    }

    @Test
    void editarUnoInexistenteEs404() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.editar(id, IMEI, "X"))
                .expectError(GpsDeviceNotFoundException.class)
                .verify();
    }

    @Test
    void darDeBajaLiberaElVehiculo() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(vehicleId, true)));

        StepVerifier.create(service.cambiarActividad(id, false))
                .assertNext(
                        d -> {
                            assertThat(d.active()).isFalse();
                            assertThat(d.vehicleId()).isNull();
                        })
                .verifyComplete();
    }

    @Test
    void asignarFijaElVehiculo() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, true)));
        when(vehiculos.buscarPorId(vehicleId)).thenReturn(Mono.just(vehiculo(VehicleStatus.IDLE)));
        when(dispositivos.vehiculoTieneOtroActivo(vehicleId, id)).thenReturn(Mono.just(false));

        StepVerifier.create(service.asignar(id, vehicleId))
                .assertNext(d -> assertThat(d.vehicleId()).isEqualTo(vehicleId))
                .verifyComplete();
    }

    @Test
    void asignarElMismoParNoCambiaNada() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(vehicleId, true)));

        StepVerifier.create(service.asignar(id, vehicleId)).expectNextCount(1).verifyComplete();

        verify(dispositivos, never()).guardar(any());
    }

    @Test
    void asignarUnoDeBajaEs409() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, false)));

        StepVerifier.create(service.asignar(id, vehicleId))
                .expectError(GpsDeviceInactiveException.class)
                .verify();
    }

    @Test
    void asignarUnoYaAsignadoAOtroVehiculoEs409() {
        when(dispositivos.buscarPorId(id))
                .thenReturn(Mono.just(dispositivo(UUID.randomUUID(), true)));

        StepVerifier.create(service.asignar(id, vehicleId))
                .expectError(DeviceAssignedToOtherVehicleException.class)
                .verify();
    }

    @Test
    void asignarAUnVehiculoConOtroDispositivoActivoEs409() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, true)));
        when(vehiculos.buscarPorId(vehicleId)).thenReturn(Mono.just(vehiculo(VehicleStatus.IDLE)));
        when(dispositivos.vehiculoTieneOtroActivo(vehicleId, id)).thenReturn(Mono.just(true));

        StepVerifier.create(service.asignar(id, vehicleId))
                .expectError(VehicleAlreadyHasDeviceException.class)
                .verify();
    }

    @Test
    void asignarAVehiculoInexistenteEs404() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, true)));
        when(vehiculos.buscarPorId(vehicleId)).thenReturn(Mono.empty());

        StepVerifier.create(service.asignar(id, vehicleId))
                .expectError(VehicleNotFoundException.class)
                .verify();
    }

    @Test
    void asignarAVehiculoRetiradoEs422() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, true)));
        when(vehiculos.buscarPorId(vehicleId))
                .thenReturn(Mono.just(vehiculo(VehicleStatus.DECOMMISSIONED)));

        StepVerifier.create(service.asignar(id, vehicleId))
                .expectError(VehicleDecommissionedException.class)
                .verify();
    }

    @Test
    void liberarEsIdempotente() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, true)));

        StepVerifier.create(service.liberar(id)).expectNextCount(1).verifyComplete();

        verify(dispositivos, never()).guardar(any());
    }

    @Test
    void liberarQuitaElVehiculo() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(vehicleId, true)));

        StepVerifier.create(service.liberar(id))
                .assertNext(d -> assertThat(d.vehicleId()).isNull())
                .verifyComplete();
    }

    @Test
    void generarTokenGuardaSoloElHashYDevuelveElTokenEnClaro() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, true)));

        StepVerifier.create(service.generarToken(id))
                .assertNext(token -> assertThat(token).hasSize(43))
                .verifyComplete();

        verify(dispositivos)
                .guardar(
                        argThat(
                                d ->
                                        d.tieneToken()
                                                && d.ingestTokenHash().length() == 64
                                                && !d.ingestTokenHash().contains("-")));
    }

    @Test
    void generarTokenOtraVezInvalidaElAnterior() {
        GpsDevice conToken = dispositivo(null, true).conTokenHash(TokenDeIngesta.hash("viejo"));
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(conToken));

        StepVerifier.create(service.generarToken(id))
                .assertNext(
                        nuevo -> {
                            assertThat(nuevo).isNotEqualTo("viejo");
                            verify(dispositivos)
                                    .guardar(
                                            argThat(
                                                    d ->
                                                            TokenDeIngesta.coincide(
                                                                            nuevo,
                                                                            d.ingestTokenHash())
                                                                    && !TokenDeIngesta.coincide(
                                                                            "viejo",
                                                                            d.ingestTokenHash())));
                        })
                .verifyComplete();
    }

    @Test
    void generarTokenDeUnoDeBajaEs409() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.just(dispositivo(null, false)));

        StepVerifier.create(service.generarToken(id))
                .expectError(GpsDeviceInactiveException.class)
                .verify();
        verify(dispositivos, never()).guardar(any());
    }

    @Test
    void generarTokenDeUnoInexistenteEs404() {
        when(dispositivos.buscarPorId(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.generarToken(id))
                .expectError(GpsDeviceNotFoundException.class)
                .verify();
    }
}
