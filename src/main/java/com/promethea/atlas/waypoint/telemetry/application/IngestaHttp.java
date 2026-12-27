package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.common.observabilidad.NombresDeMetricas;
import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitedException;
import com.promethea.atlas.waypoint.common.seguridad.TokenDeIngesta;
import com.promethea.atlas.waypoint.common.validacion.Imeis;
import com.promethea.atlas.waypoint.fleet.application.LecturaAceptada;
import com.promethea.atlas.waypoint.fleet.application.MotivoDeRechazo;
import com.promethea.atlas.waypoint.fleet.application.SenalesDeDispositivos;
import com.promethea.atlas.waypoint.telemetry.domain.CredencialDeIngestaInvalidaException;
import com.promethea.atlas.waypoint.telemetry.domain.DispositivoDesconocidoException;
import com.promethea.atlas.waypoint.telemetry.domain.DispositivoSinVehiculoException;
import com.promethea.atlas.waypoint.telemetry.domain.IngestaHttpNoConfiguradaException;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaDeDispositivo;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.time.Duration;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Recibe lo que un celular o un GPS manda por HTTP y lo publica en {@code telemetry.raw}: desde ahí
 * sigue la ingesta de siempre (deduplicación, DLT, alertas, SSE). Aquí solo se autentica al
 * dispositivo, se limita su tasa y se descarta lo imposible.
 *
 * <p>Orden: credencial ausente (401), dispositivo desconocido o de baja (404), credencial que no
 * coincide (401), sin vehículo (409), tasa excedida (429), lectura imposible (se descarta). Cuenta
 * cada resultado en {@code ingesta.http} y, si el dispositivo está registrado, anota su última
 * señal o su último rechazo.
 *
 * <p>Con Traccar, los rechazos que repetir no arregla (desconocido, de baja, sin vehículo, lectura
 * imposible) se dan por recibidos: su reenvío reintenta ante cualquier respuesta que no sea 2xx,
 * con una cola común, y un equipo mal configurado atrasaría los datos de los demás.
 */
@Service
public class IngestaHttp {

    private static final Logger LOG = LoggerFactory.getLogger(IngestaHttp.class);
    private static final Duration ESPERA_AL_ANOTAR = Duration.ofSeconds(2);

    /** Cabecera con el secreto compartido del servidor Traccar. */
    public static final String CABECERA_SECRETO = "X-Waypoint-Secreto";

    private final DispositivosDeIngesta dispositivos;
    private final PublicadorDeTelemetria publicador;
    private final LimitadorDeTasa limitador;
    private final SenalesDeDispositivos senales;
    private final IngestaHttpProperties propiedades;
    private final Clock reloj;
    private final MeterRegistry metricas;

    public IngestaHttp(
            DispositivosDeIngesta dispositivos,
            PublicadorDeTelemetria publicador,
            LimitadorDeTasa limitador,
            SenalesDeDispositivos senales,
            IngestaHttpProperties propiedades,
            Clock reloj,
            MeterRegistry metricas) {
        this.dispositivos = dispositivos;
        this.publicador = publicador;
        this.limitador = limitador;
        this.senales = senales;
        this.propiedades = propiedades;
        this.reloj = reloj;
        this.metricas = metricas;
    }

    /**
     * Ingesta de un dispositivo que se identifica con su token (protocolo OsmAnd). {@code
     * solicitud} se evalúa después de comprobar que hay token.
     *
     * <p>Una lectura inválida se descarta y se da por recibida: Traccar Client reintenta la misma
     * posición hasta recibir un 2xx, así que un error dejaría atascadas todas las siguientes. Queda
     * contada como {@code invalida}.
     */
    public Mono<Void> conToken(
            FuenteDeIngesta fuente,
            @Nullable String token,
            Supplier<SolicitudDeIngesta> solicitud) {
        if (token == null || token.isBlank()) {
            return contar(
                    fuente,
                    Mono.error(
                            () ->
                                    new CredencialDeIngestaInvalidaException(
                                            "Falta el token del dispositivo")));
        }
        Predicate<DispositivoDeIngesta> autentica =
                d -> d.tokenHash() != null && TokenDeIngesta.coincide(token, d.tokenHash());
        return contar(fuente, procesar(fuente, solicitud, autentica))
                .onErrorComplete(LecturaInvalidaException.class);
    }

    /**
     * Ingesta reenviada por un servidor Traccar, que se autentica con un secreto compartido y no
     * con un token por dispositivo. Sin secreto configurado el endpoint está apagado (503). Un
     * rechazo definitivo termina sin error; el secreto malo y el exceso de lecturas, no.
     */
    public Mono<Void> deTraccar(@Nullable String secreto, Supplier<SolicitudDeIngesta> solicitud) {
        String esperado = propiedades.traccarSecreto();
        if (esperado.isBlank()) {
            return Mono.error(
                    () ->
                            new IngestaHttpNoConfiguradaException(
                                    "La ingesta de Traccar no está habilitada en este servidor"));
        }
        if (secreto == null || !TokenDeIngesta.coincide(secreto, TokenDeIngesta.hash(esperado))) {
            return contar(
                    FuenteDeIngesta.TRACCAR,
                    Mono.error(
                            () ->
                                    new CredencialDeIngestaInvalidaException(
                                            "Falta el secreto del servidor o no coincide")));
        }
        return contar(
                        FuenteDeIngesta.TRACCAR,
                        procesar(FuenteDeIngesta.TRACCAR, solicitud, d -> true))
                .doOnError(LecturaInvalidaException.class, IngestaHttp::registrarIlegible)
                .onErrorComplete(IngestaHttp::definitivo);
    }

    private Mono<Void> procesar(
            FuenteDeIngesta fuente,
            Supplier<SolicitudDeIngesta> origen,
            Predicate<DispositivoDeIngesta> autentica) {
        return Mono.fromSupplier(origen)
                .flatMap(
                        solicitud ->
                                buscar(solicitud.imei())
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                desconocido(
                                                                        fuente, solicitud.imei())))
                                        .flatMap(d -> admitir(fuente, d, solicitud, autentica)))
                .onErrorResume(
                        LecturaInvalidaException.class,
                        e -> anotarIlegible(e, autentica).then(Mono.error(e)));
    }

    private static DispositivoDesconocidoException desconocido(
            FuenteDeIngesta fuente, String imei) {
        if (fuente == FuenteDeIngesta.TRACCAR) {
            LOG.info(
                    "La pasarela mandó un GPS que no está registrado: {}",
                    Imeis.enmascarar(Imeis.normalizar(imei)));
        }
        return new DispositivoDesconocidoException(imei);
    }

    /** Repetir el envío no lo arreglaría. */
    private static boolean definitivo(Throwable error) {
        return error instanceof DispositivoDesconocidoException
                || error instanceof DispositivoSinVehiculoException
                || error instanceof LecturaInvalidaException;
    }

    /** Si no se sabe de quién era, el log es el único rastro de la lectura descartada. */
    private static void registrarIlegible(LecturaInvalidaException error) {
        if (error.identificador() == null) {
            LOG.info("Lectura de la pasarela descartada: {}", error.getMessage());
        }
    }

    private Mono<DispositivoDeIngesta> buscar(String imei) {
        return dispositivos.buscarPorImei(Imeis.normalizar(imei));
    }

    private Mono<Void> admitir(
            FuenteDeIngesta fuente,
            DispositivoDeIngesta dispositivo,
            SolicitudDeIngesta solicitud,
            Predicate<DispositivoDeIngesta> autentica) {
        Optional<MotivoDeRechazo> cerrado = puerta(dispositivo, autentica);
        if (cerrado.isPresent()) {
            senales.rechazada(dispositivo.imei(), cerrado.get());
            return Mono.error(
                    () ->
                            cerrado.get() == MotivoDeRechazo.DISPOSITIVO_DE_BAJA
                                    ? new DispositivoDesconocidoException(solicitud.imei())
                                    : new CredencialDeIngestaInvalidaException(
                                            "El token del dispositivo no es válido"));
        }
        return publicar(dispositivo, solicitud)
                .doOnSuccess(v -> anotarAceptada(fuente, dispositivo, solicitud.lectura()))
                .doOnError(
                        e -> motivoDe(e).ifPresent(m -> senales.rechazada(dispositivo.imei(), m)));
    }

    /** Por qué el dispositivo no puede ni entregar la lectura; vacío si puede. */
    private static Optional<MotivoDeRechazo> puerta(
            DispositivoDeIngesta dispositivo, Predicate<DispositivoDeIngesta> autentica) {
        if (!dispositivo.activo()) {
            return Optional.of(MotivoDeRechazo.DISPOSITIVO_DE_BAJA);
        }
        return autentica.test(dispositivo)
                ? Optional.empty()
                : Optional.of(MotivoDeRechazo.TOKEN_INVALIDO);
    }

    /**
     * Una lectura que ni se pudo interpretar también se anota si se sabe de quién es. Un fallo aquí
     * no cambia la respuesta.
     */
    private Mono<Void> anotarIlegible(
            LecturaInvalidaException error, Predicate<DispositivoDeIngesta> autentica) {
        String id = error.identificador();
        if (id == null) {
            return Mono.empty();
        }
        return Mono.defer(() -> buscar(id))
                .timeout(ESPERA_AL_ANOTAR)
                .doOnNext(
                        d ->
                                senales.rechazada(
                                        d.imei(),
                                        puerta(d, autentica)
                                                .orElse(MotivoDeRechazo.LECTURA_INVALIDA)))
                .doOnError(e -> LOG.warn("No se pudo anotar una lectura inválida", e))
                .onErrorComplete()
                .then();
    }

    private void anotarAceptada(
            FuenteDeIngesta fuente,
            DispositivoDeIngesta dispositivo,
            LecturaDeDispositivo lectura) {
        senales.aceptada(
                dispositivo.imei(),
                fuente.senal(),
                new LecturaAceptada(
                        lectura.ts(),
                        lectura.lat(),
                        lectura.lon(),
                        lectura.speedKmh(),
                        lectura.precisionM()));
    }

    private static Optional<MotivoDeRechazo> motivoDe(Throwable error) {
        return switch (error) {
            case DispositivoSinVehiculoException e -> Optional.of(MotivoDeRechazo.SIN_VEHICULO);
            case LecturaInvalidaException e -> Optional.of(MotivoDeRechazo.LECTURA_INVALIDA);
            case RateLimitedException e -> Optional.of(MotivoDeRechazo.DEMASIADAS_LECTURAS);
            default -> Optional.empty();
        };
    }

    private Mono<Void> publicar(DispositivoDeIngesta dispositivo, SolicitudDeIngesta solicitud) {
        var vehiculo = dispositivo.vehicleId();
        if (vehiculo == null) {
            return Mono.error(() -> new DispositivoSinVehiculoException(dispositivo.imei()));
        }
        return limitador
                .exigir("ingesta:" + dispositivo.imei(), propiedades.limitePorDispositivo())
                .then(
                        Mono.defer(
                                () -> {
                                    solicitud
                                            .lectura()
                                            .validar(
                                                    reloj.instant(),
                                                    propiedades.futuroMaximo(),
                                                    propiedades.precisionMaximaM());
                                    return publicador.publicar(vehiculo, solicitud.lectura());
                                }));
    }

    private Mono<Void> contar(FuenteDeIngesta fuente, Mono<Void> operacion) {
        return operacion
                .doOnSuccess(v -> registrar(fuente, "aceptada"))
                .doOnError(e -> resultadoDe(e).ifPresent(r -> registrar(fuente, r)));
    }

    private static Optional<String> resultadoDe(Throwable error) {
        return switch (error) {
            case CredencialDeIngestaInvalidaException e -> Optional.of("token");
            case DispositivoDesconocidoException e -> Optional.of("desconocido");
            case DispositivoSinVehiculoException e -> Optional.of("sin_vehiculo");
            case LecturaInvalidaException e -> Optional.of("invalida");
            case RateLimitedException e -> Optional.of("limitada");
            default -> Optional.empty();
        };
    }

    private void registrar(FuenteDeIngesta fuente, String resultado) {
        metricas.counter(
                        NombresDeMetricas.INGESTA_HTTP,
                        "fuente",
                        fuente.etiqueta(),
                        "resultado",
                        resultado)
                .increment();
    }
}
