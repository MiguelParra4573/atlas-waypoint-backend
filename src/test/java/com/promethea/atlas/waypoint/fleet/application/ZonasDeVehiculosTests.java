package com.promethea.atlas.waypoint.fleet.application;

import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.infrastructure.persistence.JacksonPolygonFormat;
import java.util.UUID;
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

    private final GeocercasVigentesStore geocercas = mock(GeocercasVigentesStore.class);
    private final ZonasDeVehiculos zonas =
            new ZonasDeVehiculos(geocercas, new JacksonPolygonFormat(JsonMapper.builder().build()));
    private final UUID vehicleId = UUID.randomUUID();

    @Test
    void sinGeocercasNoTieneZonas() {
        when(geocercas.vigentesPara(vehicleId)).thenReturn(Flux.empty());

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(false, false, null, null))
                .verifyComplete();
    }

    @Test
    void dentroDeUnaGeocercaDevuelveSuLimite() {
        when(geocercas.vigentesPara(vehicleId))
                .thenReturn(Flux.just(Geofence.nueva("Centro", CUADRADO, 60)));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNext(new SituacionEnZonas(true, true, 60, "Centro"))
                .verifyComplete();
    }

    @Test
    void fueraDeTodasEstaFuera() {
        when(geocercas.vigentesPara(vehicleId))
                .thenReturn(Flux.just(Geofence.nueva("Centro", CUADRADO, 60)));

        StepVerifier.create(zonas.situacion(vehicleId, -10.995, -75.995))
                .expectNext(new SituacionEnZonas(true, false, null, "Centro"))
                .verifyComplete();
    }

    @Test
    void unaGeocercaGlobalCubreAUnVehiculoSinFilas() {
        when(geocercas.vigentesPara(vehicleId))
                .thenReturn(Flux.just(Geofence.nueva("Flota", CUADRADO, null, true)));

        StepVerifier.create(zonas.situacion(vehicleId, -11.995, -76.995))
                .expectNextMatches(situacion -> situacion.tieneZonas() && situacion.dentro())
                .verifyComplete();
    }

    @Test
    void fueraDeVariasNoSeSabeDeCualSalio() {
        when(geocercas.vigentesPara(vehicleId))
                .thenReturn(
                        Flux.just(
                                Geofence.nueva("Centro", CUADRADO, 60),
                                Geofence.nueva("Norte", CUADRADO, null)));

        StepVerifier.create(zonas.situacion(vehicleId, -10.995, -75.995))
                .expectNext(new SituacionEnZonas(true, false, null, null))
                .verifyComplete();
    }
}
