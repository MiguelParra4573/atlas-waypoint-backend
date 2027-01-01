package com.promethea.atlas.waypoint.alert.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** El límite que ven la pantalla y la alerta: la zona, la regla y quién de los dos lo pone. */
class LimiteVigenteTests {

    private final ZonasDelVehiculo zonas = mock(ZonasDelVehiculo.class);
    private final UUID vehicleId = UUID.randomUUID();

    private void situacion(boolean dentro, Integer limiteKmh, String zona) {
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(true, dentro, limiteKmh, zona)));
    }

    private StepVerifier.FirstStep<LimiteEnPunto> limite(Integer global) {
        var reglas = ReglasDePrueba.con(ReglasDePrueba.speeding(3, global));
        return StepVerifier.create(new LimiteVigente(reglas, zonas).en(vehicleId, -0.2, -78.5));
    }

    @Test
    void fueraDeTodasRigeElGeneralSinZona() {
        situacion(false, null, "Centro");

        limite(90).expectNext(new LimiteEnPunto(90, null, false)).verifyComplete();
    }

    @Test
    void dentroDeUnaZonaConLimiteRigeElDeLaZona() {
        situacion(true, 50, "Quito Norte");

        limite(90).expectNext(new LimiteEnPunto(50, "Quito Norte", true)).verifyComplete();
    }

    @Test
    void enUnaZonaSinLimiteRigeElGeneralYLaZonaNoLoPone() {
        situacion(true, null, "Centro");

        limite(90)
                .expectNextMatches(
                        l ->
                                l.limiteKmh() == 90
                                        && "Centro".equals(l.zona())
                                        && l.zonaDelLimite() == null)
                .verifyComplete();
    }

    @Test
    void sinNingunLimiteVaNulo() {
        situacion(false, null, null);

        limite(null).expectNext(new LimiteEnPunto(null, null, false)).verifyComplete();
    }

    @Test
    void enUnaReglaPropiaMandaElMenorDeLosDos() {
        situacion(true, 80, "Quito Norte");
        var propia =
                new ReglaDeAlerta(
                        AlertType.SPEEDING,
                        true,
                        AlertSeverity.HIGH,
                        3,
                        null,
                        60,
                        null,
                        null,
                        null,
                        UUID.randomUUID(),
                        "Motos",
                        List.of("MOTORCYCLE"));

        StepVerifier.create(
                        new LimiteVigente(ReglasDePrueba.con(), zonas)
                                .segun(propia, vehicleId, new PuntoGeo(-0.2, -78.5)))
                .expectNext(new LimiteEnPunto(60, "Quito Norte", false))
                .verifyComplete();
    }
}
