package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.domain.AlertType.SPEEDING;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class SpeedingRuleTests {

    private final ZonasDelVehiculo zonas = mock(ZonasDelVehiculo.class);
    private final EstadoDeVentanas ventanas = mock(EstadoDeVentanas.class);
    private final UUID vehicleId = UUID.randomUUID();
    private final PosicionEvaluada posicion =
            new PosicionEvaluada(
                    vehicleId, OffsetDateTime.parse("2026-12-15T10:00:00Z"), -12.05, -77.04, 100d);

    private static ReglasDeAlerta propiedades(Integer limiteGlobal) {
        return ReglasDePrueba.con(ReglasDePrueba.speeding(3, limiteGlobal));
    }

    @BeforeEach
    void preparar() {
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(false, false, null, null)));
    }

    @Test
    void lecturasSobreElLimiteHastaLlegarANDanUnaCandidata() {
        when(ventanas.sumarExceso(vehicleId)).thenReturn(Mono.just(3L));

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(posicion))
                .expectNextMatches(c -> c.type() == SPEEDING && c.vehicleId().equals(vehicleId))
                .verifyComplete();
    }

    @Test
    void conMenosDeNLecturasNoHayCandidata() {
        when(ventanas.sumarExceso(vehicleId)).thenReturn(Mono.just(2L));

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(posicion))
                .verifyComplete();
    }

    @Test
    void bajarDelLimiteReiniciaLaVentana() {
        var lenta =
                new PosicionEvaluada(vehicleId, posicion.ts(), posicion.lat(), posicion.lon(), 60d);
        when(ventanas.reiniciar(vehicleId, SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(lenta))
                .verifyComplete();
        verify(ventanas).reiniciar(vehicleId, SPEEDING);
    }

    @Test
    void elLimiteDeLaGeocercaGanaAlGlobal() {
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(true, true, 120, null)));
        when(ventanas.reiniciar(vehicleId, SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(posicion))
                .verifyComplete();
        verify(ventanas).reiniciar(vehicleId, SPEEDING);
    }

    @Test
    void sinLimiteNiGlobalNoSeEvalua() {
        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(null)).evaluar(posicion))
                .verifyComplete();
        verifyNoInteractions(ventanas);
    }

    @Test
    void sinVelocidadONoSeEvalua() {
        var sinVelocidad =
                new PosicionEvaluada(
                        vehicleId, posicion.ts(), posicion.lat(), posicion.lon(), null);

        StepVerifier.create(
                        new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(sinVelocidad))
                .verifyComplete();
        verifyNoInteractions(zonas, ventanas);
    }

    @Test
    void sinNConfiguradoNoSeEvalua() {
        var sinN = ReglasDePrueba.con(ReglasDePrueba.speeding(null, 80));

        StepVerifier.create(new SpeedingRule(zonas, ventanas, sinN).evaluar(posicion))
                .verifyComplete();
        verifyNoInteractions(zonas, ventanas);
    }

    @Test
    void cesaConUnaLecturaBajoElLimite() {
        var lenta =
                new PosicionEvaluada(vehicleId, posicion.ts(), posicion.lat(), posicion.lon(), 60d);

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).cesa(lenta))
                .expectNext(true)
                .verifyComplete();
    }

    @Test
    void noCesaMientrasSigaSobreElLimiteNiSinDatos() {
        var regla = new SpeedingRule(zonas, ventanas, propiedades(80));
        var sinVelocidad =
                new PosicionEvaluada(
                        vehicleId, posicion.ts(), posicion.lat(), posicion.lon(), null);

        StepVerifier.create(regla.cesa(posicion)).expectNext(false).verifyComplete();
        StepVerifier.create(regla.cesa(sinVelocidad)).expectNext(false).verifyComplete();
        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(null)).cesa(posicion))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void elMotivoLlevaVelocidadLimiteZonaYLugar() {
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(true, true, 60, "Centro")));
        when(ventanas.sumarExceso(vehicleId)).thenReturn(Mono.just(3L));

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(posicion))
                .assertNext(
                        c ->
                                assertThat(c.motivo())
                                        .isEqualTo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conMedida(100, 60d)
                                                        .conZona("Centro")))
                .verifyComplete();
    }

    @Test
    void fueraDeSusZonasElMotivoNoNombraNinguna() {
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(true, false, null, "Centro")));
        when(ventanas.sumarExceso(vehicleId)).thenReturn(Mono.just(3L));

        StepVerifier.create(new SpeedingRule(zonas, ventanas, propiedades(80)).evaluar(posicion))
                .assertNext(c -> assertThat(c.motivo().zoneName()).isNull())
                .verifyComplete();
    }
}
