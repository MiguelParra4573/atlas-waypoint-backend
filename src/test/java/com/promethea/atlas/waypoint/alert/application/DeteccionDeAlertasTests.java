package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.Mockito.doReturn;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.dao.DuplicateKeyException;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;
import reactor.test.publisher.PublisherProbe;

class DeteccionDeAlertasTests {

    private final UUID vehicleId = UUID.randomUUID();
    private final UUID deliveryId = UUID.randomUUID();
    private final PosicionEvaluada posicion =
            new PosicionEvaluada(
                    vehicleId, OffsetDateTime.parse("2026-12-15T10:00:00Z"), -12.05, -77.04, 100d);

    private final AlertRule regla = mock(AlertRule.class);
    private final DeteccionPorRegla porRegla = mock(DeteccionPorRegla.class);
    private final AlertStore alertas = mock(AlertStore.class);
    private final AlertChangeNotifier notificador = mock(AlertChangeNotifier.class);
    private final DatosDeVehiculos vehiculos = mock(DatosDeVehiculos.class);
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2026-12-15T10:05:00Z"), ZoneOffset.UTC);
    private final AlertService servicio =
            new AlertService(
                    alertas,
                    notificador,
                    vehiculos,
                    RELOJ,
                    new io.micrometer.core.instrument.simple.SimpleMeterRegistry());

    @BeforeEach
    void preparar() {
        when(alertas.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(notificador.cambio(any())).thenReturn(Mono.empty());
        when(regla.tipo()).thenReturn(AlertType.SPEEDING);
        when(regla.cesa(any())).thenReturn(Mono.just(false));
        when(porRegla.evaluar(any())).thenReturn(Mono.empty());
        when(vehiculos.vehiculo(any(), any())).thenReturn(Mono.just(vehiculo(true)));
        when(vehiculos.bloquearOperativo(any())).thenReturn(Mono.just(true));
        when(alertas.refrescar(any(), any())).thenReturn(Mono.empty());
        when(alertas.refrescarSubiendoMedida(any(), any(), anyDouble(), anyDouble()))
                .thenReturn(Mono.empty());
        when(alertas.resolverSiAbierta(any(), any()))
                .thenAnswer(inv -> Mono.just(abierta(vehicleId).resuelta(inv.getArgument(1))));
    }

    private VehiculoVigilado vehiculo(boolean operativo) {
        return new VehiculoVigilado(vehicleId, "PBA-0091", "VAN", operativo, false);
    }

    private DeteccionDeAlertas deteccion(Map<AlertType, AlertSeverity> severidades) {
        return new DeteccionDeAlertas(
                List.of(regla),
                alertas,
                servicio,
                reglasCon(severidades),
                porRegla,
                vehiculos,
                RELOJ);
    }

    private static ReglasDeAlerta reglasCon(Map<AlertType, AlertSeverity> severidades) {
        return ReglasDePrueba.con(
                severidades.entrySet().stream()
                        .map(e -> ReglasDePrueba.de(e.getKey(), e.getValue(), true))
                        .toArray(ReglaDeAlerta[]::new));
    }

    private DeteccionDeAlertas conSeveridades() {
        return deteccion(
                Map.of(
                        AlertType.SPEEDING, AlertSeverity.HIGH,
                        AlertType.DELIVERY_DELAYED, AlertSeverity.MEDIUM));
    }

    private static Alert abierta(UUID vehicleId) {
        return new Alert(
                UUID.randomUUID(),
                vehicleId,
                null,
                AlertType.SPEEDING,
                AlertSeverity.HIGH,
                AlertStatus.ACTIVE,
                null,
                null,
                null,
                null,
                null,
                null,
                null,
                MotivoDeAlerta.vacio());
    }

    @Test
    void sinAlertaAbiertaCreaYPublica() {
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        var captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertas).guardar(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(AlertStatus.ACTIVE);
        assertThat(captor.getValue().severity()).isEqualTo(AlertSeverity.HIGH);
        verify(notificador).cambio(captor.getValue());
    }

    @Test
    void laAlertaDeUnaReglaPropiaDeVelocidadGuardaSuNombreSinRegla() {
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());
        var propias = mock(ReglasDeAlerta.class);
        when(propias.vigente(AlertType.SPEEDING, vehicleId))
                .thenReturn(
                        Mono.just(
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
                                        List.of("MOTORCYCLE"))));

        StepVerifier.create(
                        new DeteccionDeAlertas(
                                        List.of(regla),
                                        alertas,
                                        servicio,
                                        propias,
                                        porRegla,
                                        vehiculos,
                                        RELOJ)
                                .evaluar(posicion))
                .verifyComplete();

        var captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertas).guardar(captor.capture());
        assertThat(captor.getValue().ruleName()).isEqualTo("Motos");
        // Sin ruleId: sigue habiendo una abierta por vehículo y tipo.
        assertThat(captor.getValue().ruleId()).isNull();
    }

    @Test
    void conAlertaAbiertaActualizaYNoPublica() {
        Alert existente = abierta(vehicleId);
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.just(existente));

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas).refrescar(existente.id(), OffsetDateTime.now(RELOJ));
        // Guardar la fila entera reabriría una que otro resolvió entretanto.
        verify(alertas, never()).guardar(any());
        verifyNoInteractions(notificador);
    }

    @Test
    void unaCarreraEnElIndiceSeTrataComoRepeticion() {
        Alert existente = abierta(vehicleId);
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING))
                .thenReturn(Mono.empty())
                .thenReturn(Mono.just(existente));
        doReturn(Mono.error(new DuplicateKeyException("uk_alert_abierta")))
                .when(alertas)
                .guardar(any());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas).guardar(any());
        verify(alertas).refrescar(existente.id(), OffsetDateTime.now(RELOJ));
        verify(alertas, times(2)).buscarAbierta(vehicleId, AlertType.SPEEDING);
        verifyNoInteractions(notificador);
    }

    @Test
    void soloDeliveryDelayedLlevaDeliveryId() {
        when(alertas.buscarAbierta(any(), any())).thenReturn(Mono.empty());
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.deEntrega(vehicleId, deliveryId)))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        var deteccion =
                new DeteccionDeAlertas(
                        List.of(regla, regla),
                        alertas,
                        servicio,
                        reglasCon(
                                Map.of(
                                        AlertType.SPEEDING, AlertSeverity.HIGH,
                                        AlertType.DELIVERY_DELAYED, AlertSeverity.MEDIUM)),
                        porRegla,
                        vehiculos,
                        RELOJ);

        StepVerifier.create(deteccion.evaluar(posicion)).verifyComplete();

        var captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertas, times(2)).guardar(captor.capture());
        assertThat(captor.getAllValues())
                .extracting(Alert::type, Alert::deliveryId)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple(AlertType.DELIVERY_DELAYED, deliveryId),
                        org.assertj.core.groups.Tuple.tuple(AlertType.SPEEDING, null));
    }

    @Test
    void unTipoDesactivadoNoCreaAlerta() {
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());
        var desactivada =
                new DeteccionDeAlertas(
                        List.of(regla),
                        alertas,
                        servicio,
                        ReglasDePrueba.con(
                                ReglasDePrueba.de(AlertType.SPEEDING, AlertSeverity.HIGH, false)),
                        porRegla,
                        vehiculos,
                        RELOJ);

        StepVerifier.create(desactivada.evaluar(posicion)).verifyComplete();

        verify(alertas, never()).guardar(any());
        verifyNoInteractions(notificador);
    }

    @Test
    void unTipoDesactivadoSigueResolviendoLaAbierta() {
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());
        when(regla.cesa(posicion)).thenReturn(Mono.just(true));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING))
                .thenReturn(Mono.just(abierta(vehicleId)));
        when(notificador.cambio(any())).thenReturn(Mono.empty());
        var desactivada =
                new DeteccionDeAlertas(
                        List.of(regla),
                        alertas,
                        servicio,
                        ReglasDePrueba.con(
                                ReglasDePrueba.de(AlertType.SPEEDING, AlertSeverity.HIGH, false)),
                        porRegla,
                        vehiculos,
                        RELOJ);

        StepVerifier.create(desactivada.evaluar(posicion)).verifyComplete();

        verify(alertas).resolverSiAbierta(any(), any());
    }

    @Test
    void unaReglaSinCandidataNoTocaLaBase() {
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verifyNoInteractions(alertas, notificador);
    }

    @Test
    void unFalloDeLaReglaSaleTalCual() {
        when(regla.evaluar(posicion)).thenReturn(Mono.error(new IllegalStateException("redis")));

        StepVerifier.create(conSeveridades().evaluar(posicion))
                .expectError(IllegalStateException.class)
                .verify();
    }

    @Test
    void unFalloDeUnaReglaDeFabricaNoImpideLasPropiasYSigueSaliendo() {
        when(regla.evaluar(posicion)).thenReturn(Mono.error(new IllegalStateException("redis")));
        var propias = PublisherProbe.<Void>empty();
        when(porRegla.evaluar(posicion)).thenReturn(propias.mono());

        StepVerifier.create(conSeveridades().evaluar(posicion))
                .expectErrorMessage("redis")
                .verify();

        propias.assertWasSubscribed();
    }

    @Test
    void sinFallosLasPropiasSeEvaluanUnaSolaVez() {
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());
        var propias = PublisherProbe.<Void>empty();
        when(porRegla.evaluar(posicion)).thenReturn(propias.mono());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(porRegla).evaluar(posicion);
    }

    @Test
    void alCesarLaCondicionResuelveLaAlertaAbierta() {
        Alert existente = abierta(vehicleId);
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());
        when(regla.cesa(posicion)).thenReturn(Mono.just(true));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.just(existente));

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas)
                .resolverSiAbierta(existente.id(), OffsetDateTime.parse("2026-12-15T10:05:00Z"));
        var captor = ArgumentCaptor.forClass(Alert.class);
        verify(notificador).cambio(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(AlertStatus.RESOLVED);
    }

    @Test
    void alCesarSinAlertaAbiertaNoGuardaNada() {
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());
        when(regla.cesa(posicion)).thenReturn(Mono.just(true));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas, never()).guardar(any());
    }

    @Test
    void sinCeseNiCandidataLaAlertaAbiertaSigueAbierta() {
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas, never()).buscarAbierta(any(), any());
        verify(alertas, never()).guardar(any());
    }

    @Test
    void conCandidataNoPreguntaPorElCese() {
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(regla, never()).cesa(any());
    }

    @Test
    void laAlertaNuevaLlevaElMotivoDeLaCandidata() {
        MotivoDeAlerta motivo =
                MotivoDeAlerta.en(posicion.punto()).conMedida(100, 80d).conZona("Centro");
        when(regla.evaluar(posicion))
                .thenReturn(
                        Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING).conMotivo(motivo)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        var captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertas).guardar(captor.capture());
        assertThat(captor.getValue().motivo()).isEqualTo(motivo);
    }

    @Test
    void laRepeticionDeUnExcesoOfreceSubirLaVelocidadSinPublicar() {
        Alert existente = abierta(vehicleId);
        when(regla.evaluar(posicion))
                .thenReturn(
                        Mono.just(
                                Candidata.de(vehicleId, AlertType.SPEEDING)
                                        .conMotivo(
                                                MotivoDeAlerta.en(posicion.punto())
                                                        .conMedida(130, 80d))));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.just(existente));

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas)
                .refrescarSubiendoMedida(existente.id(), OffsetDateTime.now(RELOJ), 130d, 80d);
        verifyNoInteractions(notificador);
    }

    @Test
    void deUnVehiculoDeBajaNoSeEvaluaNada() {
        when(vehiculos.vehiculo(any(), any())).thenReturn(Mono.just(vehiculo(false)));

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(regla, never()).evaluar(any());
        verify(regla, never()).cesa(any());
        verify(porRegla, never()).evaluar(any());
        verifyNoInteractions(alertas, notificador);
    }
}
