package com.promethea.atlas.waypoint.fleet.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.JacksonPolygonFormat;
import java.time.Clock;
import java.time.Instant;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.test.StepVerifier;
import tools.jackson.databind.json.JsonMapper;

class ZonasDeVehiculosTests {

    private static final String CUADRADO =
            """
            [{"lat":-12.00,"lon":-77.00},{"lat":-12.00,"lon":-76.99},
             {"lat":-11.99,"lon":-76.99},{"lat":-11.99,"lon":-77.00}]
            """;

    private static final Instant AHORA = Instant.parse("2026-12-15T10:00:00Z");

    private final GeocercasVigentesStore geocercas = mock(GeocercasVigentesStore.class);
    private final Clock reloj = mock(Clock.class);
    private final ZonasDeVehiculos zonas =
            new ZonasDeVehiculos(
                    geocercas, new JacksonPolygonFormat(JsonMapper.builder().build()), reloj);
    private final UUID vehicleId = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(reloj.instant()).thenReturn(AHORA);
    }

    private GeocercaVigente asignada(Geofence geocerca) {
        return new GeocercaVigente(geocerca, geocerca.fleetWide() ? Set.of() : Set.of(vehicleId));
    }

    @Test
    void sinGeocercasNoTieneZonas() {
        when(geocercas.vigentes()).thenReturn(Flux.empty());

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(false, false, null, null))
                .verifyComplete();
    }

    @Test
    void dentroDeUnaGeocercaDevuelveSuLimite() {
        when(geocercas.vigentes())
                .thenReturn(Flux.just(asignada(Geofence.nueva("Centro", CUADRADO, 60))));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(true, true, 60, "Centro"))
                .verifyComplete();
    }

    @Test
    void fueraDeTodasEstaFuera() {
        when(geocercas.vigentes())
                .thenReturn(Flux.just(asignada(Geofence.nueva("Centro", CUADRADO, 60))));

        StepVerifier.create(zonas.situacion(vehicleId, -10.995, -75.995))
                .expectNext(new SituacionEnZonas(true, false, null, "Centro"))
                .verifyComplete();
    }

    @Test
    void unaGeocercaGlobalCubreAUnVehiculoSinFilas() {
        when(geocercas.vigentes())
                .thenReturn(Flux.just(asignada(Geofence.nueva("Flota", CUADRADO, null, true))));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNextMatches(situacion -> situacion.tieneZonas() && situacion.dentro())
                .verifyComplete();
    }

    @Test
    void fueraDeVariasNoSeSabeDeCualSalio() {
        when(geocercas.vigentes())
                .thenReturn(
                        Flux.just(
                                asignada(Geofence.nueva("Centro", CUADRADO, 60)),
                                asignada(Geofence.nueva("Norte", CUADRADO, null))));

        StepVerifier.create(zonas.situacion(vehicleId, -10.995, -75.995))
                .expectNext(new SituacionEnZonas(true, false, null, null))
                .verifyComplete();
    }

    @Test
    void dondeSeSuperponenMandaElLimiteMasBajo() {
        when(geocercas.vigentes())
                .thenReturn(
                        Flux.just(
                                asignada(Geofence.nueva("A sin límite", CUADRADO, null)),
                                asignada(Geofence.nueva("Norte", CUADRADO, 50)),
                                asignada(Geofence.nueva("Colegio", CUADRADO, 30))));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(true, true, 30, "Colegio"))
                .verifyComplete();
    }

    @Test
    void laGeocercaDeOtroVehiculoNoCuenta() {
        when(geocercas.vigentes())
                .thenReturn(
                        Flux.just(
                                new GeocercaVigente(
                                        Geofence.nueva("Centro", CUADRADO, 60),
                                        Set.of(UUID.randomUUID()))));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(false, false, null, null))
                .verifyComplete();
    }

    @Test
    void releeAlVencerLaCacheOAlInvalidarla() {
        when(geocercas.vigentes())
                .thenReturn(Flux.just(asignada(Geofence.nueva("Centro", CUADRADO, 60))));

        zonas.situacion(vehicleId, -11.995, -76.995).block();
        zonas.situacion(vehicleId, -11.995, -76.995).block();
        verify(geocercas, times(1)).vigentes();

        zonas.invalidar();
        zonas.situacion(vehicleId, -11.995, -76.995).block();
        verify(geocercas, times(2)).vigentes();

        when(reloj.instant()).thenReturn(AHORA.plus(ZonasDeVehiculos.VIGENCIA));
        zonas.situacion(vehicleId, -11.995, -76.995).block();
        verify(geocercas, times(3)).vigentes();
    }

    @Test
    void siLaBaseNoRespondeAlReleerSigueConLaUltimaCache() {
        when(geocercas.vigentes())
                .thenReturn(Flux.just(asignada(Geofence.nueva("Centro", CUADRADO, 60))))
                .thenReturn(Flux.error(new IllegalStateException("base")));
        zonas.situacion(vehicleId, -11.995, -76.995).block();
        when(reloj.instant()).thenReturn(AHORA.plus(ZonasDeVehiculos.VIGENCIA));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(true, true, 60, "Centro"))
                .verifyComplete();
    }
}
