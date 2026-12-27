package com.promethea.atlas.waypoint.telemetry.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitedException;
import com.promethea.atlas.waypoint.common.seguridad.TokenDeIngesta;
import com.promethea.atlas.waypoint.fleet.application.FuenteDeSenal;
import com.promethea.atlas.waypoint.fleet.application.LecturaAceptada;
import com.promethea.atlas.waypoint.fleet.application.MotivoDeRechazo;
import com.promethea.atlas.waypoint.fleet.application.SenalesDeDispositivos;
import com.promethea.atlas.waypoint.telemetry.domain.CredencialDeIngestaInvalidaException;
import com.promethea.atlas.waypoint.telemetry.domain.DispositivoDesconocidoException;
import com.promethea.atlas.waypoint.telemetry.domain.DispositivoSinVehiculoException;
import com.promethea.atlas.waypoint.telemetry.domain.IngestaHttpNoConfiguradaException;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class IngestaHttpTests {

    private static final Instant AHORA = Instant.parse("2026-12-20T10:00:00Z");
    private static final String IMEI = "490154203237518";
    private static final String TOKEN = "token-de-prueba";
    private static final String SECRETO = "secreto-de-traccar";

    private final DispositivosDeIngesta dispositivos = mock(DispositivosDeIngesta.class);
    private final PublicadorDeTelemetria publicador = mock(PublicadorDeTelemetria.class);
    private final LimitadorDeTasa limitador = mock(LimitadorDeTasa.class);
    private final SenalesDeDispositivos senales = mock(SenalesDeDispositivos.class);
    private final SimpleMeterRegistry metricas = new SimpleMeterRegistry();
    private final UUID vehiculo = UUID.randomUUID();
    private IngestaHttp ingesta;

    @BeforeEach
    void preparar() {
        ingesta = nueva(SECRETO);
        when(limitador.exigir(anyString(), anyInt())).thenReturn(Mono.empty());
        when(publicador.publicar(any(), any())).thenReturn(Mono.empty());
        dispositivo(true, vehiculo, TokenDeIngesta.hash(TOKEN));
    }

    private IngestaHttp nueva(String secreto) {
        return new IngestaHttp(
                dispositivos,
                publicador,
                limitador,
                senales,
                new IngestaHttpProperties(secreto, 200, 120, Duration.ofMinutes(5)),
                Clock.fixed(AHORA, ZoneOffset.UTC),
                metricas);
    }

    private void dispositivo(boolean activo, UUID vehicleId, String hash) {
        when(dispositivos.buscarPorImei(IMEI))
                .thenReturn(Mono.just(new DispositivoDeIngesta(IMEI, activo, vehicleId, hash)));
    }

    private static SolicitudDeIngesta solicitud(double lat, Double precision, Instant ts) {
        return new SolicitudDeIngesta(
                IMEI, LecturaDeDispositivo.de(ts, lat, -77.04, 36d, 90d, precision));
    }

    private static SolicitudDeIngesta buena() {
        return solicitud(-12.05, 10d, AHORA);
    }

    private double contados(String fuente, String resultado) {
        var contador =
                metricas.find("ingesta.http").tag("fuente", fuente).tag("resultado", resultado);
        return contador.counter() == null ? 0 : contador.counter().count();
    }

    @Test
    void conTokenValidoPublicaLaLecturaDelVehiculoYCuenta() {
        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .verifyComplete();

        verify(publicador).publicar(vehiculo, buena().lectura());
        verify(limitador).exigir("ingesta:" + IMEI, 120);
        assertThat(contados("osmand", "aceptada")).isEqualTo(1);
    }

    @Test
    void sinTokenEs401YNoBuscaNada() {
        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, null, () -> buena()))
                .expectError(CredencialDeIngestaInvalidaException.class)
                .verify();

        verify(dispositivos, never()).buscarPorImei(any());
        assertThat(contados("osmand", "token")).isEqualTo(1);
    }

    @Test
    void conOtroTokenEs401YNoPublica() {
        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, "otro", () -> buena()))
                .expectError(CredencialDeIngestaInvalidaException.class)
                .verify();

        verify(publicador, never()).publicar(any(), any());
    }

    @Test
    void unDispositivoSinTokenGeneradoNoAceptaNinguno() {
        dispositivo(true, vehiculo, null);

        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .expectError(CredencialDeIngestaInvalidaException.class)
                .verify();
    }

    @Test
    void unImeiQueNoExisteEs404() {
        when(dispositivos.buscarPorImei(IMEI)).thenReturn(Mono.empty());

        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .expectError(DispositivoDesconocidoException.class)
                .verify();
        assertThat(contados("osmand", "desconocido")).isEqualTo(1);
    }

    @Test
    void unDispositivoDeBajaEs404() {
        dispositivo(false, null, TokenDeIngesta.hash(TOKEN));

        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .expectError(DispositivoDesconocidoException.class)
                .verify();
    }

    @Test
    void sinVehiculoEs409() {
        dispositivo(true, null, TokenDeIngesta.hash(TOKEN));

        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .expectError(DispositivoSinVehiculoException.class)
                .verify();
        assertThat(contados("osmand", "sin_vehiculo")).isEqualTo(1);
    }

    @Test
    void siSeExcedeLaTasaNoSePublica() {
        when(limitador.exigir(anyString(), anyInt()))
                .thenReturn(Mono.error(new RateLimitedException(Duration.ofSeconds(30))));

        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .expectError(RateLimitedException.class)
                .verify();

        verify(publicador, never()).publicar(any(), any());
        assertThat(contados("osmand", "limitada")).isEqualTo(1);
    }

    @Test
    void unaLecturaImposibleSeDescartaSinErrorYNoSePublica() {
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND, TOKEN, () -> solicitud(95, 10d, AHORA)))
                .verifyComplete();
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND, TOKEN, () -> solicitud(-12, 500d, AHORA)))
                .verifyComplete();
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND,
                                TOKEN,
                                () -> solicitud(-12, 10d, AHORA.plus(Duration.ofMinutes(6)))))
                .verifyComplete();

        verify(publicador, never()).publicar(any(), any());
        assertThat(contados("osmand", "invalida")).isEqualTo(3);
    }

    @Test
    void unaPosicionSinCoordenadasSeDescartaSinError() {
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND,
                                TOKEN,
                                () -> {
                                    throw new LecturaInvalidaException("Faltan lat y lon");
                                }))
                .verifyComplete();

        verify(publicador, never()).publicar(any(), any());
        assertThat(contados("osmand", "invalida")).isEqualTo(1);
    }

    @Test
    void unaLecturaImposibleDeTraccarSeDaPorRecibida() {
        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> solicitud(95, 10d, AHORA)))
                .verifyComplete();

        verify(publicador, never()).publicar(any(), any());
        assertThat(contados("traccar", "invalida")).isEqualTo(1);
    }

    @Test
    void traccarConElSecretoCorrectoNoPideTokenDeDispositivo() {
        dispositivo(true, vehiculo, null);

        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> buena())).verifyComplete();

        verify(publicador).publicar(vehiculo, buena().lectura());
        assertThat(contados("traccar", "aceptada")).isEqualTo(1);
    }

    @Test
    void traccarConOtroSecretoOSinSecretoEs401() {
        StepVerifier.create(ingesta.deTraccar("otro", () -> buena()))
                .expectError(CredencialDeIngestaInvalidaException.class)
                .verify();
        StepVerifier.create(ingesta.deTraccar(null, () -> buena()))
                .expectError(CredencialDeIngestaInvalidaException.class)
                .verify();

        verify(dispositivos, never()).buscarPorImei(any());
        assertThat(contados("traccar", "token")).isEqualTo(2);
    }

    @Test
    void traccarSinSecretoConfiguradoEs503AunqueLleguePorTodo() {
        StepVerifier.create(nueva("").deTraccar("", () -> buena()))
                .expectError(IngestaHttpNoConfiguradaException.class)
                .verify();
    }

    private void anotado(MotivoDeRechazo motivo) {
        verify(senales).rechazada(IMEI, motivo);
        verify(senales, never()).aceptada(any(), any(), any());
    }

    @Test
    void unaLecturaAceptadaSeAnotaConSuFuente() {
        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .verifyComplete();

        verify(senales)
                .aceptada(
                        IMEI,
                        FuenteDeSenal.CELULAR,
                        new LecturaAceptada(AHORA, -12.05, -77.04, 36, 10d));
        verify(senales, never()).rechazada(any(), any());
    }

    @Test
    void unTokenQueNoEsSeAnotaComoRechazo() {
        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, "otro", () -> buena()))
                .expectError(CredencialDeIngestaInvalidaException.class)
                .verify();

        anotado(MotivoDeRechazo.TOKEN_INVALIDO);
    }

    @Test
    void unDispositivoDeBajaSeAnota() {
        dispositivo(false, null, TokenDeIngesta.hash(TOKEN));

        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> buena())).verifyComplete();

        anotado(MotivoDeRechazo.DISPOSITIVO_DE_BAJA);
    }

    @Test
    void sinVehiculoSeAnota() {
        dispositivo(true, null, TokenDeIngesta.hash(TOKEN));

        StepVerifier.create(ingesta.conToken(FuenteDeIngesta.OSMAND, TOKEN, () -> buena()))
                .verifyError();

        anotado(MotivoDeRechazo.SIN_VEHICULO);
    }

    @Test
    void elExcesoDeLecturasSeAnota() {
        when(limitador.exigir(anyString(), anyInt()))
                .thenReturn(Mono.error(new RateLimitedException(Duration.ofSeconds(30))));

        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> buena())).verifyError();

        anotado(MotivoDeRechazo.DEMASIADAS_LECTURAS);
    }

    @Test
    void unaLecturaImposibleSeAnota() {
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND, TOKEN, () -> solicitud(95, 10d, AHORA)))
                .verifyComplete();

        anotado(MotivoDeRechazo.LECTURA_INVALIDA);
    }

    @Test
    void unaLecturaIlegibleSeAnotaSiSeSabeDeQuienEs() {
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND,
                                TOKEN,
                                () -> {
                                    throw new LecturaInvalidaException("Faltan lat y lon")
                                            .delDispositivo(IMEI);
                                }))
                .verifyComplete();

        anotado(MotivoDeRechazo.LECTURA_INVALIDA);
    }

    @Test
    void unaLecturaIlegibleConTokenMaloSeAnotaComoTokenInvalido() {
        StepVerifier.create(
                        ingesta.conToken(
                                FuenteDeIngesta.OSMAND,
                                "otro",
                                () -> {
                                    throw new LecturaInvalidaException("Faltan lat y lon")
                                            .delDispositivo(IMEI);
                                }))
                .verifyComplete();

        anotado(MotivoDeRechazo.TOKEN_INVALIDO);
    }

    @Test
    void traccarDaPorRecibidoLoDesconocidoYLoQueNoTieneVehiculo() {
        dispositivo(true, null, null);
        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> buena())).verifyComplete();

        when(dispositivos.buscarPorImei(IMEI)).thenReturn(Mono.empty());
        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> buena())).verifyComplete();

        verify(publicador, never()).publicar(any(), any());
        assertThat(contados("traccar", "sin_vehiculo")).isEqualTo(1);
        assertThat(contados("traccar", "desconocido")).isEqualTo(1);
    }

    @Test
    void unFalloDelPublicadorNoSeAnota() {
        when(publicador.publicar(any(), any()))
                .thenReturn(Mono.error(new IllegalStateException("sin Kafka")));

        StepVerifier.create(ingesta.deTraccar(SECRETO, () -> buena())).verifyError();

        verify(senales, never()).rechazada(any(), any());
        verify(senales, never()).aceptada(any(), any(), any());
    }
}
