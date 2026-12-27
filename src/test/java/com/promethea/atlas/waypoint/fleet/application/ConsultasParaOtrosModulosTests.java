package com.promethea.atlas.waypoint.fleet.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.AuditInfo;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import com.promethea.atlas.waypoint.fleet.domain.VehicleStatus;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** Lo que fleet exporta para el pico y placa: datos del vehículo y punto en una geocerca. */
class ConsultasParaOtrosModulosTests {

    private static final LocalDate HASTA = LocalDate.of(2027, 3, 10);

    private final VehicleStore vehiculos = mock(VehicleStore.class);
    private final GeofenceStore geocercas = mock(GeofenceStore.class);
    private final PolygonFormat formato = mock(PolygonFormat.class);
    private final UUID id = UUID.randomUUID();

    private Vehicle vehiculo(VehicleStatus estado, ExencionPicoPlaca exencion) {
        return Vehicle.reconstituir(id, "PBA1231", "VAN", 100, estado, AuditInfo.vacia(), exencion);
    }

    @Test
    void laExencionValeHastaSuUltimoDiaIncluido() {
        when(vehiculos.buscarPorId(id))
                .thenReturn(
                        Mono.just(
                                vehiculo(
                                        VehicleStatus.IDLE,
                                        new ExencionPicoPlaca("Salud", HASTA))));

        StepVerifier.create(new ConsultaDeVehiculos(vehiculos).porId(id))
                .expectNextMatches(
                        v -> v.operativo() && v.exentoEn(HASTA) && !v.exentoEn(HASTA.plusDays(1)))
                .verifyComplete();
    }

    @Test
    void elDadoDeBajaNoEsOperativoYSinExencionNoEstaExento() {
        when(vehiculos.buscarPorId(id))
                .thenReturn(Mono.just(vehiculo(VehicleStatus.DECOMMISSIONED, null)));

        StepVerifier.create(new ConsultaDeVehiculos(vehiculos).porId(id))
                .expectNextMatches(v -> !v.operativo() && !v.exentoEn(HASTA))
                .verifyComplete();
    }

    private PuntoEnGeocerca puntoEn(boolean activa) {
        var geocerca = Geofence.nueva("Perímetro", "poligono", null).conActividad(activa);
        when(geocercas.buscarPorId(id)).thenReturn(Mono.just(geocerca));
        when(formato.leer("poligono"))
                .thenReturn(
                        new Polygon(
                                List.of(
                                        new Vertex(0, 0),
                                        new Vertex(0, 10),
                                        new Vertex(10, 10),
                                        new Vertex(10, 0))));
        return new PuntoEnGeocerca(geocercas, formato);
    }

    @Test
    void distingueDentroDeFuera() {
        var punto = puntoEn(true);

        StepVerifier.create(punto.nombreSiContiene(id, 5, 5))
                .expectNext("Perímetro")
                .verifyComplete();
        StepVerifier.create(punto.nombreSiContiene(id, 20, 5)).verifyComplete();
        StepVerifier.create(punto.activa(id)).expectNext(true).verifyComplete();
    }

    @Test
    void laDesactivadaNoCuentaComoZona() {
        var punto = puntoEn(false);

        StepVerifier.create(punto.nombreSiContiene(id, 5, 5)).verifyComplete();
        StepVerifier.create(punto.activa(id)).expectNext(false).verifyComplete();
    }

    @Test
    void laInexistenteNoCuentaComoZona() {
        when(geocercas.buscarPorId(id)).thenReturn(Mono.empty());
        var punto = new PuntoEnGeocerca(geocercas, formato);

        StepVerifier.create(punto.nombreSiContiene(id, 5, 5)).verifyComplete();
        StepVerifier.create(punto.activa(id)).expectNext(false).verifyComplete();
    }
}
