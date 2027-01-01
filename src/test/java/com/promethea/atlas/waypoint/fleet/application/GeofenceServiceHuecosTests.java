package com.promethea.atlas.waypoint.fleet.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.DuplicateGeofenceNameException;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.GeofenceNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import com.promethea.atlas.waypoint.fleet.domain.InvalidPolygonException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleNotFoundException;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class GeofenceServiceHuecosTests {

    private static final List<Vertex> TRIANGULO =
            List.of(new Vertex(-0.2, -78.5), new Vertex(-0.2, -78.4), new Vertex(-0.1, -78.4));

    private final UUID id = UUID.randomUUID();
    private final UUID vehiculoId = UUID.randomUUID();
    private GeofenceStore geocercas;
    private VehicleStore vehiculos;
    private final ZonasDeVehiculos zonas = mock(ZonasDeVehiculos.class);
    private GeofenceService service;
    private Geofence existente;

    @BeforeEach
    void setUp() {
        geocercas = mock(GeofenceStore.class);
        vehiculos = mock(VehicleStore.class);
        PolygonFormat formato = mock(PolygonFormat.class);
        service = new GeofenceService(geocercas, vehiculos, formato, zonas);
        existente = new Geofence(id, "Centro", "X", null, true, null, false, GeofencePurpose.OTHER);

        when(formato.escribir(any())).thenReturn("Y");
        when(geocercas.buscarPorId(id)).thenReturn(Mono.just(existente));
        when(geocercas.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
    }

    @Test
    void editarCambiaNombreYAlcance() {
        when(geocercas.existeNombreDeOtra("Norte", id)).thenReturn(Mono.just(false));

        StepVerifier.create(service.editar(id, "Norte", TRIANGULO, 40, true))
                .assertNext(
                        g -> {
                            assertThat(g.name()).isEqualTo("Norte");
                            assertThat(g.fleetWide()).isTrue();
                            assertThat(g.speedLimitKmh()).isEqualTo(40);
                        })
                .verifyComplete();
    }

    @Test
    void editarSinNombreNiAlcanceLosConserva() {
        StepVerifier.create(service.editar(id, null, TRIANGULO, null, null))
                .assertNext(
                        g -> {
                            assertThat(g.name()).isEqualTo("Centro");
                            assertThat(g.fleetWide()).isFalse();
                        })
                .verifyComplete();

        verify(geocercas, never()).existeNombreDeOtra(any(), any());
    }

    @Test
    void editarConNombreDeOtraFallaSinGuardar() {
        when(geocercas.existeNombreDeOtra("Norte", id)).thenReturn(Mono.just(true));

        StepVerifier.create(service.editar(id, "Norte", TRIANGULO, null, null))
                .expectError(DuplicateGeofenceNameException.class)
                .verify();

        verify(geocercas, never()).guardar(any());
    }

    @Test
    void editarConPoligonoEnMonoFallaSinGuardar() {
        List<Vertex> mono =
                List.of(
                        new Vertex(-0.2, -78.5),
                        new Vertex(-0.1, -78.4),
                        new Vertex(-0.1, -78.5),
                        new Vertex(-0.2, -78.4));

        StepVerifier.create(service.editar(id, null, mono, null, null))
                .expectError(InvalidPolygonException.class)
                .verify();

        verify(geocercas, never()).guardar(any());
    }

    @Test
    void reactivarEsIdempotente() {
        Geofence inactiva = existente.conActividad(false);
        when(geocercas.buscarPorId(id)).thenReturn(Mono.just(inactiva));

        StepVerifier.create(service.reactivar(id))
                .assertNext(g -> assertThat(g.active()).isTrue())
                .verifyComplete();

        when(geocercas.buscarPorId(id)).thenReturn(Mono.just(existente));
        StepVerifier.create(service.reactivar(id)).expectNextCount(1).verifyComplete();
        verify(geocercas).guardar(any());
    }

    @Test
    void reactivarInexistenteDa404() {
        UUID otra = UUID.randomUUID();
        when(geocercas.buscarPorId(otra)).thenReturn(Mono.empty());

        StepVerifier.create(service.reactivar(otra))
                .expectError(GeofenceNotFoundException.class)
                .verify();
    }

    @Test
    void desasignarValidaExistenciaYQuita() {
        when(vehiculos.buscarPorId(vehiculoId))
                .thenReturn(Mono.just(Vehicle.nuevo("ABC-123", "VAN", null)));
        when(geocercas.desasignar(vehiculoId, id)).thenReturn(Mono.empty());

        StepVerifier.create(service.desasignar(vehiculoId, id)).verifyComplete();

        verify(geocercas).desasignar(vehiculoId, id);
    }

    @Test
    void desasignarConVehiculoInexistenteDa404() {
        when(vehiculos.buscarPorId(vehiculoId)).thenReturn(Mono.empty());

        StepVerifier.create(service.desasignar(vehiculoId, id))
                .expectError(VehicleNotFoundException.class)
                .verify();

        verify(geocercas, never()).desasignar(any(), any());
    }

    @Test
    void vehiculosAsignadosCombinaPaginaYTotal() {
        when(vehiculos.listarAsignadosAGeocerca(any(), any()))
                .thenReturn(Flux.just(Vehicle.nuevo("ABC-123", "VAN", null)));
        when(vehiculos.contarAsignadosAGeocerca(id)).thenReturn(Mono.just(7L));

        StepVerifier.create(service.vehiculosAsignados(id, new PageParams(0, 1)))
                .assertNext(
                        pagina -> {
                            assertThat(pagina.items()).hasSize(1);
                            assertThat(pagina.total()).isEqualTo(7L);
                        })
                .verifyComplete();
    }
}
