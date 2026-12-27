package com.promethea.atlas.waypoint.alert.application;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** Lo que el barrido hace cuando no puede leer: dejar la alerta como está. */
class CierreDeReglasPropiasTests {

    private final UUID reglaId = UUID.randomUUID();
    private final UUID vehiculo = UUID.randomUUID();
    private final Alert abierta =
            new Alert(
                    UUID.randomUUID(),
                    vehiculo,
                    null,
                    AlertType.ZONE_ENTRY,
                    AlertSeverity.LOW,
                    AlertStatus.ACTIVE,
                    null,
                    null,
                    null,
                    null,
                    null,
                    reglaId,
                    "Puerto",
                    MotivoDeAlerta.vacio());

    private final AlertStore alertas = mock(AlertStore.class);
    private final AlertService servicio = mock(AlertService.class);
    private final ReglaDeAlertaStore reglas = mock(ReglaDeAlertaStore.class);
    private final DatosDeVehiculos vehiculos = mock(DatosDeVehiculos.class);
    private final CondicionDeRegla zona = mock(CondicionDeRegla.class);
    private CierreDeReglasPropias cierre;

    @BeforeEach
    void preparar() {
        when(zona.tipo()).thenReturn(AlertType.ZONE_ENTRY);
        cierre =
                new CierreDeReglasPropias(
                        alertas,
                        servicio,
                        reglas,
                        vehiculos,
                        List.of(zona),
                        new BarridoReglasPropiasProperties(true, Duration.ofSeconds(60)),
                        Clock.fixed(Instant.parse("2026-12-14T12:00:00Z"), ZoneOffset.UTC));
        when(alertas.abiertasDeTipo(AlertType.ZONE_ENTRY)).thenReturn(Flux.just(abierta));
        when(alertas.abiertasDeTipo(AlertType.OFF_HOURS)).thenReturn(Flux.empty());
        when(reglas.listar()).thenReturn(Flux.just(regla()));
        when(vehiculos.vehiculo(any(), any()))
                .thenReturn(
                        Mono.just(new VehiculoVigilado(vehiculo, "PBA1231", "VAN", true, false)));
    }

    private ReglaDeAlerta regla() {
        return new ReglaDeAlerta(
                AlertType.ZONE_ENTRY,
                true,
                AlertSeverity.LOW,
                null,
                null,
                null,
                null,
                null,
                null,
                reglaId,
                "Puerto",
                List.of("VAN"),
                UUID.randomUUID(),
                null);
    }

    @Test
    void siNoSeLeenLasReglasLaPasadaFallaYNoCierraNada() {
        when(reglas.listar()).thenReturn(Flux.error(new IllegalStateException("base")));

        StepVerifier.create(cierre.barrer()).expectError(IllegalStateException.class).verify();

        verifyNoInteractions(servicio);
    }

    @Test
    void siNoSeLeeElVehiculoLaAlertaSigueAbierta() {
        when(vehiculos.vehiculo(any(), any()))
                .thenReturn(Mono.error(new IllegalStateException("base")));

        StepVerifier.create(cierre.barrer()).verifyComplete();

        verify(servicio, never()).resolver(any());
    }

    @Test
    void siNoSeLeeLaZonaLaAlertaSigueAbierta() {
        when(zona.sigueCumpliendose(any(), any(), any()))
                .thenReturn(Mono.error(new IllegalStateException("base")));

        StepVerifier.create(cierre.barrer()).verifyComplete();

        verify(servicio, never()).resolver(any());
    }

    @Test
    void sinAlertasAbiertasNoLeeLasReglas() {
        when(alertas.abiertasDeTipo(AlertType.ZONE_ENTRY)).thenReturn(Flux.empty());

        StepVerifier.create(cierre.barrer()).verifyComplete();

        verify(reglas, never()).listar();
    }
}
