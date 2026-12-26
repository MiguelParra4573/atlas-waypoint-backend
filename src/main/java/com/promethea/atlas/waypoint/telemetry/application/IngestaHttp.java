package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.common.observabilidad.NombresDeMetricas;
import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitedException;
import com.promethea.atlas.waypoint.common.seguridad.TokenDeIngesta;
import com.promethea.atlas.waypoint.common.validacion.Imeis;
import com.promethea.atlas.waypoint.telemetry.domain.CredencialDeIngestaInvalidaException;
import com.promethea.atlas.waypoint.telemetry.domain.DispositivoDesconocidoException;
import com.promethea.atlas.waypoint.telemetry.domain.DispositivoSinVehiculoException;
import com.promethea.atlas.waypoint.telemetry.domain.IngestaHttpNoConfiguradaException;
import com.promethea.atlas.waypoint.telemetry.domain.LecturaInvalidaException;
import io.micrometer.core.instrument.MeterRegistry;
import java.time.Clock;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Recibe lo que un celular o un GPS manda por HTTP y lo publica en {@code telemetry.raw}: desde ahí
 * sigue la ingesta de siempre (deduplicación, DLT, alertas, SSE). Aquí solo se autentica al
 * dispositivo, se limita su tasa y se descarta lo imposible.
 *
 * <p>Orden: credencial ausente (401), dispositivo desconocido o de baja (404), credencial que no
 * coincide (401), sin vehículo (409), tasa excedida (429), lectura imposible (se descarta si viene
 * de un celular, 422 si viene de Traccar). Cuenta cada resultado en {@code ingesta.http}.
 */
@Service
public class IngestaHttp {

    /** Cabecera con el secreto compartido del servidor Traccar. */
    public static final String CABECERA_SECRETO = "X-Waypoint-Secreto";

    private final DispositivosDeIngesta dispositivos;
    private final PublicadorDeTelemetria publicador;
    private final LimitadorDeTasa limitador;
    private final IngestaHttpProperties propiedades;
    private final Clock reloj;
    private final MeterRegistry metricas;

    public IngestaHttp(
            DispositivosDeIngesta dispositivos,
            PublicadorDeTelemetria publicador,
            LimitadorDeTasa limitador,
            IngestaHttpProperties propiedades,
            Clock reloj,
            MeterRegistry metricas) {
        this.dispositivos = dispositivos;
        this.publicador = publicador;
        this.limitador = limitador;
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
        return contar(fuente, procesar(solicitud, autentica))
                .onErrorComplete(LecturaInvalidaException.class);
    }

    /**
     * Ingesta reenviada por un servidor Traccar, que se autentica con un secreto compartido y no
     * con un token por dispositivo. Sin secreto configurado el endpoint está apagado (503).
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
        return contar(FuenteDeIngesta.TRACCAR, procesar(solicitud, d -> true));
    }

    private Mono<Void> procesar(
            Supplier<SolicitudDeIngesta> origen, Predicate<DispositivoDeIngesta> autentica) {
        return Mono.fromSupplier(origen)
                .flatMap(
                        solicitud ->
                                dispositivos
                                        .buscarPorImei(Imeis.normalizar(solicitud.imei()))
                                        .filter(DispositivoDeIngesta::activo)
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                new DispositivoDesconocidoException(
                                                                        solicitud.imei())))
                                        .filter(autentica)
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                new CredencialDeIngestaInvalidaException(
                                                                        "El token del dispositivo"
                                                                                + " no es válido")))
                                        .flatMap(d -> publicar(d, solicitud)));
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
