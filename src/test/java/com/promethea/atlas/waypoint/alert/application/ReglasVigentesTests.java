package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.application.UltimasSenales.UltimaSenal;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** Qué regla rige para cada vehículo y cómo la usan las reglas y el barrido. */
class ReglasVigentesTests {

    private static final Instant AHORA = Instant.parse("2026-12-15T10:00:00Z");

    private final TiposDeVehiculo tipos = mock(TiposDeVehiculo.class);
    private final ReglaDeAlertaStore store = mock(ReglaDeAlertaStore.class);
    private final ZonasDelVehiculo zonas = mock(ZonasDelVehiculo.class);
    private final EstadoDeVentanas ventanas = mock(EstadoDeVentanas.class);
    private final ReglasDeAlerta reglas =
            new ReglasDeAlerta(store, tipos, Clock.fixed(AHORA, ZoneOffset.UTC));

    private final UUID moto = UUID.randomUUID();
    private final UUID camion = UUID.randomUUID();

    @BeforeEach
    void preparar() {
        when(tipos.delVehiculo(moto)).thenReturn(Mono.just("MOTORCYCLE"));
        when(tipos.delVehiculo(camion)).thenReturn(Mono.just("TRUCK"));
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(false, false, null, null)));
        when(ventanas.sumarExceso(any())).thenReturn(Mono.just(3L));
        when(ventanas.reiniciar(any(), any())).thenReturn(Mono.empty());
    }

    private void enLaBase(ReglaDeAlerta... filas) {
        when(store.listar()).thenReturn(Flux.fromIterable(Arrays.asList(filas)));
    }

    private static ReglaDeAlerta propia(
            AlertType tipo, boolean activa, Integer limiteKmh, Integer sinSenalS) {
        return new ReglaDeAlerta(
                tipo,
                activa,
                AlertSeverity.HIGH,
                tipo == AlertType.SPEEDING ? 3 : null,
                null,
                limiteKmh,
                sinSenalS,
                null,
                null,
                UUID.randomUUID(),
                "Motos " + tipo,
                List.of("MOTORCYCLE"));
    }

    private PosicionEvaluada posicion(UUID vehiculo, double velocidad) {
        return new PosicionEvaluada(
                vehiculo, AHORA.atOffset(ZoneOffset.UTC), -12.05, -77.04, velocidad);
    }

    private SpeedingRule velocidad() {
        return new SpeedingRule(new LimiteVigente(reglas, zonas), ventanas, reglas);
    }

    @Test
    void laPropiaActivaReemplazaSoloParaSusTipos() {
        var motos = propia(AlertType.SPEEDING, true, 60, null);
        enLaBase(motos);

        assertThat(reglas.vigente(AlertType.SPEEDING, moto).block()).isEqualTo(motos);
        assertThat(reglas.vigente(AlertType.SPEEDING, camion).block().deFabrica()).isTrue();
    }

    @Test
    void sinPropiasActivasNoSeConsultaElTipo() {
        enLaBase(propia(AlertType.SPEEDING, false, 60, null));

        assertThat(reglas.vigente(AlertType.SPEEDING, moto).block().deFabrica()).isTrue();
        assertThat(reglas.vigente(AlertType.LONG_STOP, moto).block().deFabrica()).isTrue();
        verifyNoInteractions(tipos);
    }

    @Test
    void siNoSePuedeLeerElTipoRigeLaDeFabrica() {
        enLaBase(propia(AlertType.SPEEDING, true, 60, null));
        when(tipos.delVehiculo(moto)).thenReturn(Mono.error(new IllegalStateException("base")));

        StepVerifier.create(reglas.vigente(AlertType.SPEEDING, moto))
                .expectNextMatches(ReglaDeAlerta::deFabrica)
                .verifyComplete();
    }

    @Test
    void todasVanLasDeFabricaPrimeroYLuegoLasPropias() {
        var motos = propia(AlertType.SPEEDING, false, 60, null);
        enLaBase(motos);

        List<ReglaDeAlerta> todas = reglas.todas().collectList().block();

        assertThat(todas).hasSize(7).last().isEqualTo(motos);
        assertThat(todas.subList(0, 6))
                .extracting(ReglaDeAlerta::type)
                // ZONE_ENTRY y OFF_HOURS no tienen regla de fábrica.
                .containsExactly(
                        AlertType.SPEEDING,
                        AlertType.GEOFENCE_EXIT,
                        AlertType.LONG_STOP,
                        AlertType.NO_SIGNAL,
                        AlertType.DELIVERY_DELAYED,
                        AlertType.PICO_Y_PLACA);
    }

    @Test
    void laMotoExcedeASesentaYElCamionNo() {
        enLaBase(propia(AlertType.SPEEDING, true, 60, null));

        StepVerifier.create(velocidad().evaluar(posicion(moto, 70)))
                .expectNextMatches(
                        c -> c.vehicleId().equals(moto) && c.type() == AlertType.SPEEDING)
                .verifyComplete();
        StepVerifier.create(velocidad().evaluar(posicion(camion, 70))).verifyComplete();
        StepVerifier.create(velocidad().cesa(posicion(moto, 70)))
                .expectNext(false)
                .verifyComplete();
        StepVerifier.create(velocidad().cesa(posicion(moto, 60))).expectNext(true).verifyComplete();
    }

    @Test
    void conGeocercaMandaElMenorEnEvaluarYEnCesa() {
        enLaBase(propia(AlertType.SPEEDING, true, 60, null));
        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(true, true, 120, null)));

        StepVerifier.create(velocidad().evaluar(posicion(moto, 70)))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(velocidad().cesa(posicion(moto, 70)))
                .expectNext(false)
                .verifyComplete();

        when(zonas.situacion(any(), any()))
                .thenReturn(Mono.just(new SituacionEnZona(true, true, 30, null)));

        StepVerifier.create(velocidad().evaluar(posicion(moto, 40)))
                .expectNextCount(1)
                .verifyComplete();
        StepVerifier.create(velocidad().cesa(posicion(moto, 40)))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void elBarridoAplicaElUmbralDeCadaVehiculoAunqueLaDeFabricaEsteApagada() {
        var fabricaApagada = ReglasDePrueba.de(AlertType.NO_SIGNAL, AlertSeverity.MEDIUM, false);
        enLaBase(fabricaApagada, propia(AlertType.NO_SIGNAL, true, null, 600));
        UltimasSenales senales = mock(UltimasSenales.class);
        DeteccionDeAlertas deteccion = mock(DeteccionDeAlertas.class);
        when(deteccion.registrar(any())).thenReturn(Mono.empty());
        var hace = AHORA.minusSeconds(900).atOffset(ZoneOffset.UTC);
        var reciente = AHORA.minusSeconds(300).atOffset(ZoneOffset.UTC);
        UUID otraMoto = UUID.randomUUID();
        when(tipos.delVehiculo(otraMoto)).thenReturn(Mono.just("MOTORCYCLE"));
        when(senales.deVehiculosOperativos())
                .thenReturn(
                        Flux.just(
                                new UltimaSenal(moto, hace, -0.18, -78.48),
                                new UltimaSenal(otraMoto, reciente, -0.18, -78.48),
                                new UltimaSenal(camion, hace, -0.18, -78.48)));

        new DeteccionDeSinSenal(senales, deteccion, reglas, Clock.fixed(AHORA, ZoneOffset.UTC))
                .barrer()
                .block();

        // Solo la moto callada: el umbral propio es de 600 s y lleva 900.
        verify(deteccion)
                .registrar(
                        Candidata.de(moto, AlertType.NO_SIGNAL)
                                .conMotivo(
                                        MotivoDeAlerta.en(new PuntoGeo(-0.18, -78.48))
                                                .conMedida(15, 10d)));
        verify(deteccion).registrar(any());
    }

    @Test
    void laParadaUsaElUmbralDeLaPropia() {
        var motos =
                new ReglaDeAlerta(
                        AlertType.LONG_STOP,
                        true,
                        AlertSeverity.LOW,
                        null,
                        600,
                        null,
                        null,
                        null,
                        null,
                        UUID.randomUUID(),
                        "Motos",
                        List.of("MOTORCYCLE"));
        enLaBase(motos);
        EntregasVigiladas entregas = mock(EntregasVigiladas.class);
        when(entregas.puntosCercanos(any())).thenReturn(Flux.empty());
        OffsetDateTime hace = AHORA.minusSeconds(300).atOffset(ZoneOffset.UTC);
        when(ventanas.inicioDeParada(any(), any())).thenReturn(Mono.just(hace));
        var regla = new LongStopRule(entregas, ventanas, reglas);

        // 300 s: pasa los 120 de fábrica (camión) y no los 600 de la propia (moto).
        StepVerifier.create(regla.evaluar(posicion(moto, 0))).verifyComplete();
        StepVerifier.create(regla.evaluar(posicion(camion, 0))).expectNextCount(1).verifyComplete();
    }
}
