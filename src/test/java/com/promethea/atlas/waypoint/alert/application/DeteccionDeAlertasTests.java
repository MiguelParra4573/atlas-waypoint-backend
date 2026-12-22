package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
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

class DeteccionDeAlertasTests {

    private final UUID vehicleId = UUID.randomUUID();
    private final UUID deliveryId = UUID.randomUUID();
    private final PosicionEvaluada posicion =
            new PosicionEvaluada(
                    vehicleId, OffsetDateTime.parse("2026-12-15T10:00:00Z"), -12.05, -77.04, 100d);

    private final AlertRule regla = mock(AlertRule.class);
    private final AlertStore alertas = mock(AlertStore.class);
    private final PublicadorDeAlertas publicador = mock(PublicadorDeAlertas.class);

    @BeforeEach
    void preparar() {
        when(alertas.guardar(any())).thenAnswer(inv -> Mono.just(inv.getArgument(0)));
        when(publicador.publicar(any())).thenReturn(Mono.empty());
        when(regla.tipo()).thenReturn(AlertType.SPEEDING);
        when(regla.cesa(any())).thenReturn(Mono.just(false));
    }

    private AlertService servicio() {
        return new AlertService(
                alertas, Clock.fixed(Instant.parse("2026-12-15T10:05:00Z"), ZoneOffset.UTC));
    }

    private DeteccionDeAlertas deteccion(Map<AlertType, AlertSeverity> severidades) {
        return new DeteccionDeAlertas(
                List.of(regla),
                alertas,
                publicador,
                new AlertasProperties(null, null, null, severidades, "alerts.events"),
                servicio());
    }

    private DeteccionDeAlertas conSeveridades() {
        return deteccion(
                Map.of(
                        AlertType.SPEEDING, AlertSeverity.HIGH,
                        AlertType.DELIVERY_DELAYED, AlertSeverity.MEDIUM));
    }

    private static Alert abierta(UUID vehicleId) {
        return Alert.nueva(vehicleId, AlertType.SPEEDING, AlertSeverity.HIGH);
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
        verify(publicador).publicar(captor.getValue());
    }

    @Test
    void conAlertaAbiertaActualizaYNoPublica() {
        Alert existente = abierta(vehicleId);
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.just(existente));

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas).guardar(existente);
        verifyNoInteractions(publicador);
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
                .doReturn(Mono.just(existente))
                .when(alertas)
                .guardar(any());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verify(alertas, times(2)).guardar(any());
        verify(alertas, times(2)).buscarAbierta(vehicleId, AlertType.SPEEDING);
        verifyNoInteractions(publicador);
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
                        publicador,
                        new AlertasProperties(
                                null,
                                null,
                                null,
                                Map.of(
                                        AlertType.SPEEDING, AlertSeverity.HIGH,
                                        AlertType.DELIVERY_DELAYED, AlertSeverity.MEDIUM),
                                "alerts.events"),
                        servicio());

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
    void sinSeveridadParaElTipoNoCreaAlerta() {
        when(regla.evaluar(posicion))
                .thenReturn(Mono.just(Candidata.de(vehicleId, AlertType.SPEEDING)));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.empty());

        StepVerifier.create(deteccion(Map.of()).evaluar(posicion)).verifyComplete();

        verify(alertas, never()).guardar(any());
        verifyNoInteractions(publicador);
    }

    @Test
    void unaReglaSinCandidataNoTocaLaBase() {
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        verifyNoInteractions(alertas, publicador);
    }

    @Test
    void unFalloDeLaReglaSaleTalCual() {
        when(regla.evaluar(posicion)).thenReturn(Mono.error(new IllegalStateException("redis")));

        StepVerifier.create(conSeveridades().evaluar(posicion))
                .expectError(IllegalStateException.class)
                .verify();
    }

    @Test
    void alCesarLaCondicionResuelveLaAlertaAbierta() {
        Alert existente = abierta(vehicleId);
        when(regla.evaluar(posicion)).thenReturn(Mono.empty());
        when(regla.cesa(posicion)).thenReturn(Mono.just(true));
        when(alertas.buscarAbierta(vehicleId, AlertType.SPEEDING)).thenReturn(Mono.just(existente));

        StepVerifier.create(conSeveridades().evaluar(posicion)).verifyComplete();

        var captor = ArgumentCaptor.forClass(Alert.class);
        verify(alertas).guardar(captor.capture());
        assertThat(captor.getValue().status()).isEqualTo(AlertStatus.RESOLVED);
        assertThat(captor.getValue().resolvedAt())
                .isEqualTo(OffsetDateTime.parse("2026-12-15T10:05:00Z"));
        verifyNoInteractions(publicador);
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
}
