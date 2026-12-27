package com.promethea.atlas.waypoint.alert.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertNotActiveException;
import com.promethea.atlas.waypoint.alert.domain.AlertNotFoundException;
import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertStatus;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

/** Prueba unitaria del caso de uso, con {@link AlertStore} simulado y la hora fija. */
class AlertServiceTests {

    private final AlertStore alertas = mock(AlertStore.class);
    private final Clock reloj = Clock.fixed(Instant.parse("2026-12-15T10:00:00Z"), ZoneOffset.UTC);
    private final AlertChangeNotifier notificador = mock(AlertChangeNotifier.class);
    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final DatosDeVehiculos vehiculos = mock(DatosDeVehiculos.class);
    private final AlertService service =
            new AlertService(alertas, notificador, vehiculos, reloj, metricas);

    private final UUID id = UUID.randomUUID();
    private final UUID usuario = UUID.randomUUID();
    private final OffsetDateTime ahora = OffsetDateTime.now(reloj);
    private final Alert activa =
            new Alert(
                    id,
                    UUID.randomUUID(),
                    null,
                    AlertType.SPEEDING,
                    AlertSeverity.HIGH,
                    AlertStatus.ACTIVE,
                    ahora.minusMinutes(5),
                    ahora.minusMinutes(1),
                    null,
                    null,
                    null,
                    null,
                    null,
                    MotivoDeAlerta.vacio());

    {
        when(notificador.cambio(any())).thenReturn(Mono.empty());
        when(vehiculos.bloquearOperativo(any())).thenReturn(Mono.just(true));
        // Por defecto el UPDATE condicionado no cambia nada.
        when(alertas.resolverSiAbierta(any(), any())).thenReturn(Mono.empty());
    }

    @Test
    void reconocerDejaQuienYCuando() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(true));
        when(alertas.buscar(id)).thenReturn(Mono.just(activa.reconocida(usuario, ahora)));

        StepVerifier.create(service.reconocer(id, usuario))
                .assertNext(
                        alerta -> {
                            assertThat(alerta.status()).isEqualTo(AlertStatus.ACKNOWLEDGED);
                            assertThat(alerta.acknowledgedBy()).isEqualTo(usuario);
                            assertThat(alerta.acknowledgedAt()).isEqualTo(ahora);
                        })
                .verifyComplete();
        verify(alertas).reconocerSiActiva(id, usuario, ahora);
    }

    @Test
    void reconocerDosVecesDa409() {
        Alert yaReconocida = activa.reconocida(UUID.randomUUID(), ahora.minusMinutes(1));
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(false));
        when(alertas.buscar(id)).thenReturn(Mono.just(yaReconocida));

        StepVerifier.create(service.reconocer(id, usuario))
                .expectError(AlertNotActiveException.class)
                .verify();
    }

    @Test
    void reconocerUnaResueltaDa409() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(false));
        when(alertas.buscar(id)).thenReturn(Mono.just(activa.resuelta(ahora)));

        StepVerifier.create(service.reconocer(id, usuario))
                .expectError(AlertNotActiveException.class)
                .verify();
    }

    @Test
    void alertaInexistenteDa404() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(false));
        when(alertas.buscar(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.reconocer(id, usuario))
                .expectError(AlertNotFoundException.class)
                .verify();
    }

    @Test
    void reconocerNoResuelve() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(true));
        when(alertas.buscar(id)).thenReturn(Mono.just(activa.reconocida(usuario, ahora)));

        StepVerifier.create(service.reconocer(id, usuario))
                .assertNext(
                        alerta -> {
                            assertThat(alerta.status().abierta()).isTrue();
                            assertThat(alerta.resolvedAt()).isNull();
                        })
                .verifyComplete();
    }

    @Test
    void resolverAbiertaDejaLaAlertaResueltaConLaHora() {
        when(alertas.buscarAbierta(activa.vehicleId(), AlertType.SPEEDING))
                .thenReturn(Mono.just(activa));
        when(alertas.resolverSiAbierta(id, ahora)).thenReturn(Mono.just(activa.resuelta(ahora)));

        StepVerifier.create(service.resolverAbierta(activa.vehicleId(), AlertType.SPEEDING))
                .verifyComplete();

        verify(alertas, never()).guardar(any());
        verify(notificador).cambio(activa.resuelta(ahora));
    }

    @Test
    void siOtroLaCerroAntesNoHayEvento() {
        when(alertas.buscarAbierta(activa.vehicleId(), AlertType.SPEEDING))
                .thenReturn(Mono.just(activa));

        StepVerifier.create(service.resolverAbierta(activa.vehicleId(), AlertType.SPEEDING))
                .verifyComplete();

        verify(notificador, never()).cambio(any());
    }

    @Test
    void resolverSinAlertaAbiertaNoGuardaNada() {
        when(alertas.buscarAbierta(any(), any())).thenReturn(Mono.empty());

        StepVerifier.create(service.resolverAbierta(UUID.randomUUID(), AlertType.LONG_STOP))
                .verifyComplete();

        verify(alertas, never()).resolverSiAbierta(any(), any());
    }

    @Test
    void resolverPorEntregaCierraLasAbiertasDeEsaEntrega() {
        UUID entrega = UUID.randomUUID();
        when(alertas.abiertasDeEntrega(entrega)).thenReturn(Flux.just(activa));
        when(alertas.resolverSiAbierta(id, ahora)).thenReturn(Mono.just(activa.resuelta(ahora)));

        StepVerifier.create(service.resolverPorEntrega(entrega)).verifyComplete();

        verify(notificador).cambio(activa.resuelta(ahora));
    }

    @Test
    void reconocerRegistraElEventoConElEstadoNuevo() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(true));
        Alert reconocida = activa.reconocida(usuario, ahora);
        when(alertas.buscar(id)).thenReturn(Mono.just(reconocida));

        StepVerifier.create(service.reconocer(id, usuario)).expectNextCount(1).verifyComplete();

        verify(notificador).cambio(reconocida);
    }

    @Test
    void reconocerQueNoGanaNoRegistraEvento() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(false));
        when(alertas.buscar(id)).thenReturn(Mono.just(activa.reconocida(usuario, ahora)));

        StepVerifier.create(service.reconocer(id, usuario))
                .expectError(AlertNotActiveException.class)
                .verify();

        verify(notificador, never()).cambio(any());
    }

    @Test
    void siElEventoFallaReconocerFalla() {
        when(alertas.reconocerSiActiva(any(), any(), any())).thenReturn(Mono.just(true));
        when(alertas.buscar(id)).thenReturn(Mono.just(activa.reconocida(usuario, ahora)));
        when(notificador.cambio(any())).thenReturn(Mono.error(new IllegalStateException("outbox")));

        StepVerifier.create(service.reconocer(id, usuario))
                .expectError(IllegalStateException.class)
                .verify();
    }

    @Test
    void crearGuardaYRegistraElEvento() {
        Alert nueva = Alert.nueva(activa.vehicleId(), AlertType.SPEEDING, AlertSeverity.HIGH);
        when(alertas.guardar(nueva)).thenReturn(Mono.just(activa));

        StepVerifier.create(service.crear(nueva)).expectNext(activa).verifyComplete();

        verify(notificador).cambio(activa);
    }

    @Test
    void crearCuentaLaAlertaPorTipo() {
        Alert nueva = Alert.nueva(activa.vehicleId(), AlertType.SPEEDING, AlertSeverity.HIGH);
        when(alertas.guardar(nueva)).thenReturn(Mono.just(activa));

        service.crear(nueva).block();

        assertThat(metricas.counter("alertas.creadas", "tipo", "SPEEDING").count()).isEqualTo(1d);
        assertThat(metricas.counter("alertas.creadas", "tipo", "LONG_STOP").count()).isZero();
    }

    @Test
    void crearDuplicadaNoCuenta() {
        Alert nueva = Alert.nueva(activa.vehicleId(), AlertType.SPEEDING, AlertSeverity.HIGH);
        when(alertas.guardar(nueva)).thenReturn(Mono.error(new DuplicateKeyException("uk")));

        service.crear(nueva).onErrorResume(e -> Mono.empty()).block();

        assertThat(metricas.counter("alertas.creadas", "tipo", "SPEEDING").count()).isZero();
    }

    @Test
    void crearDuplicadaFallaSinEvento() {
        Alert nueva = Alert.nueva(activa.vehicleId(), AlertType.SPEEDING, AlertSeverity.HIGH);
        when(alertas.guardar(nueva)).thenReturn(Mono.error(new DuplicateKeyException("uk")));

        StepVerifier.create(service.crear(nueva)).expectError(DuplicateKeyException.class).verify();

        verify(notificador, never()).cambio(any());
    }

    @Test
    void resolverGuardaResueltaYRegistraElEvento() {
        when(alertas.resolverSiAbierta(id, ahora)).thenReturn(Mono.just(activa.resuelta(ahora)));

        StepVerifier.create(service.resolver(id))
                .assertNext(
                        alerta -> {
                            assertThat(alerta.status()).isEqualTo(AlertStatus.RESOLVED);
                            assertThat(alerta.resolvedAt()).isEqualTo(ahora);
                        })
                .verifyComplete();

        verify(notificador).cambio(activa.resuelta(ahora));
    }

    @Test
    void resolverUnaResueltaNoHaceNada() {
        Alert resuelta = activa.resuelta(ahora.minusMinutes(1));
        when(alertas.buscar(id)).thenReturn(Mono.just(resuelta));

        StepVerifier.create(service.resolver(id)).expectNext(resuelta).verifyComplete();

        verify(notificador, never()).cambio(any());
    }

    @Test
    void resolverInexistenteDa404() {
        when(alertas.buscar(id)).thenReturn(Mono.empty());

        StepVerifier.create(service.resolver(id))
                .expectError(AlertNotFoundException.class)
                .verify();
    }

    @Test
    void reconocerVariasAvisaUnaVezPorCadaCambiadaYOmiteElResto() {
        UUID otra = UUID.randomUUID();
        Alert reconocida = activa.reconocida(usuario, ahora);
        when(alertas.reconocerActivas(java.util.List.of(otra, id), usuario, ahora))
                .thenReturn(Flux.just(reconocida));

        StepVerifier.create(service.reconocerVarias(java.util.List.of(otra, id, otra, id), usuario))
                .assertNext(
                        resultado -> {
                            assertThat(resultado.reconocidas()).containsExactly(id);
                            assertThat(resultado.omitidas()).containsExactly(otra);
                        })
                .verifyComplete();

        verify(notificador).cambio(reconocida);
    }

    @Test
    void paraUnVehiculoDeBajaNoSeCreaNada() {
        when(vehiculos.bloquearOperativo(any())).thenReturn(Mono.just(false));

        StepVerifier.create(
                        service.crear(
                                Alert.nueva(
                                        UUID.randomUUID(), AlertType.SPEEDING, AlertSeverity.HIGH)))
                .verifyComplete();

        verify(alertas, never()).guardar(any());
        verifyNoInteractions(notificador);
    }

    @Test
    void laBajaResuelveTodasConUnEventoPorCadaUna() {
        Alert una = activa.resuelta(ahora);
        Alert otra = activa.reconocida(usuario, ahora).resuelta(ahora);
        when(alertas.resolverDeVehiculo(una.vehicleId(), ahora)).thenReturn(Flux.just(una, otra));

        StepVerifier.create(service.resolverPorBaja(una.vehicleId())).verifyComplete();

        verify(notificador).cambio(una);
        verify(notificador).cambio(otra);
    }
}
