package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.domain.AlertType.GEOFENCE_EXIT;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class GeofenceExitRuleTests {

    private final ZonasDelVehiculo zonas = mock(ZonasDelVehiculo.class);
    private final GeofenceExitRule regla = new GeofenceExitRule(zonas);
    private final UUID vehicleId = UUID.randomUUID();
    private final PosicionEvaluada posicion =
            new PosicionEvaluada(
                    vehicleId, OffsetDateTime.parse("2026-12-15T10:00:00Z"), -12.05, -77.04, 40d);

    private void situacion(SituacionEnZona situacion) {
        when(zonas.situacion(any(), any())).thenReturn(Mono.just(situacion));
    }

    @Test
    void fueraDeTodasSusGeocercasHayCandidata() {
        situacion(new SituacionEnZona(true, false, null, null));

        StepVerifier.create(regla.evaluar(posicion))
                .expectNextMatches(c -> c.type() == GEOFENCE_EXIT && c.deliveryId() == null)
                .verifyComplete();
    }

    @Test
    void dentroDeUnaGeocercaNoHayCandidata() {
        situacion(new SituacionEnZona(true, true, null, null));

        StepVerifier.create(regla.evaluar(posicion)).verifyComplete();
    }

    @Test
    void sinGeocercasNoSeEvalua() {
        situacion(new SituacionEnZona(false, false, null, null));

        StepVerifier.create(regla.evaluar(posicion)).verifyComplete();
    }

    @Test
    void cesaAlVolverDentroOSinGeocercas() {
        situacion(new SituacionEnZona(true, true, null, null));
        StepVerifier.create(regla.cesa(posicion)).expectNext(true).verifyComplete();

        situacion(new SituacionEnZona(false, false, null, null));
        StepVerifier.create(regla.cesa(posicion)).expectNext(true).verifyComplete();
    }

    @Test
    void noCesaMientrasSigaFuera() {
        situacion(new SituacionEnZona(true, false, null, null));

        StepVerifier.create(regla.cesa(posicion)).expectNext(false).verifyComplete();
    }

    @Test
    void elMotivoLlevaElLugarYLaZonaQueVengaEnLaSituacion() {
        situacion(new SituacionEnZona(true, false, null, "Centro"));

        StepVerifier.create(regla.evaluar(posicion))
                .assertNext(
                        c ->
                                assertThat(c.motivo())
                                        .isEqualTo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conZona("Centro")))
                .verifyComplete();
    }
}
