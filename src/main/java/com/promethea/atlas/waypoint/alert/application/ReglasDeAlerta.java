package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaInvalidaException;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaNoEncontradaException;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * La configuración vigente de las reglas de alerta (P18), con una caché corta en memoria que se
 * invalida al guardar. Las reglas y la detección preguntan aquí en vez de leer {@code
 * application.properties}: cambiar un umbral surte efecto sin reiniciar.
 *
 * <p>Si la base no responde al releer, se sigue con la última caché; si nunca hubo, con los valores
 * sembrados ({@link ReglaDeAlerta#porDefecto}).
 */
@Service
public class ReglasDeAlerta {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(ReglasDeAlerta.class);

    private record Cache(Map<AlertType, ReglaDeAlerta> reglas, Instant cargadaEn) {}

    private final ReglaDeAlertaStore store;
    private final Clock reloj;
    private final AtomicReference<@Nullable Cache> cache = new AtomicReference<>();

    public ReglasDeAlerta(ReglaDeAlertaStore store, Clock reloj) {
        this.store = store;
        this.reloj = reloj;
    }

    /** La regla vigente de un tipo. */
    public Mono<ReglaDeAlerta> de(AlertType tipo) {
        return vigentes().map(reglas -> reglas.getOrDefault(tipo, ReglaDeAlerta.porDefecto(tipo)));
    }

    /** Las cinco reglas, en el orden de {@link AlertType}. */
    public Flux<ReglaDeAlerta> todas() {
        return vigentes()
                .flatMapMany(
                        reglas ->
                                Flux.fromArray(AlertType.values())
                                        .map(
                                                tipo ->
                                                        reglas.getOrDefault(
                                                                tipo,
                                                                ReglaDeAlerta.porDefecto(tipo))));
    }

    /**
     * Valida y guarda la regla de un tipo; invalida la caché. {@code 404} si el tipo no existe,
     * {@code 422} con el campo si algún valor está fuera de rango o no es del tipo.
     */
    public Mono<ReglaDeAlerta> actualizar(
            String tipo, CambioDeRegla cambio, @Nullable UUID usuario) {
        return Mono.defer(
                () -> {
                    AlertType type = tipoDe(tipo);
                    AlertSeverity severidad = severidadDe(cambio.severity());
                    validarParametros(type, cambio);
                    var regla =
                            new ReglaDeAlerta(
                                    type,
                                    cambio.enabled(),
                                    severidad,
                                    cambio.lecturasDeExceso(),
                                    cambio.paradaMinimaS(),
                                    cambio.limiteGlobalKmh(),
                                    cambio.sinSenalS(),
                                    OffsetDateTime.now(reloj),
                                    usuario);
                    return store.guardar(regla).doOnSuccess(guardada -> invalidar());
                });
    }

    /** Descarta la caché: la siguiente lectura va a la base. */
    public void invalidar() {
        cache.set(null);
    }

    private Mono<Map<AlertType, ReglaDeAlerta>> vigentes() {
        Cache actual = cache.get();
        Instant ahora = reloj.instant();
        if (actual != null && ahora.isBefore(actual.cargadaEn().plus(VIGENCIA))) {
            return Mono.just(actual.reglas());
        }
        return store.listar()
                .collectMap(ReglaDeAlerta::type)
                .map(
                        leidas -> {
                            var reglas = new EnumMap<AlertType, ReglaDeAlerta>(AlertType.class);
                            reglas.putAll(leidas);
                            cache.set(new Cache(reglas, ahora));
                            return (Map<AlertType, ReglaDeAlerta>) reglas;
                        })
                .onErrorResume(
                        error -> {
                            LOG.warn(
                                    "No se pudo leer alert_rule_config; se usa la última caché",
                                    error);
                            return Mono.just(
                                    actual != null
                                            ? actual.reglas()
                                            : Map.<AlertType, ReglaDeAlerta>of());
                        });
    }

    private static AlertType tipoDe(String tipo) {
        return Arrays.stream(AlertType.values())
                .filter(t -> t.name().equals(tipo))
                .findFirst()
                .orElseThrow(() -> new ReglaDeAlertaNoEncontradaException(tipo));
    }

    private static AlertSeverity severidadDe(@Nullable String severidad) {
        return Arrays.stream(AlertSeverity.values())
                .filter(s -> s.name().equals(severidad))
                .findFirst()
                .orElseThrow(
                        () ->
                                new ReglaDeAlertaInvalidaException(
                                        "severity", "La severidad debe ser LOW, MEDIUM o HIGH"));
    }

    private static void validarParametros(AlertType tipo, CambioDeRegla c) {
        boolean speeding = tipo == AlertType.SPEEDING;
        parametro("lecturasDeExceso", c.lecturasDeExceso(), speeding, 1, 20, tipo);
        parametro("limiteGlobalKmh", c.limiteGlobalKmh(), speeding, 5, 200, tipo);
        parametro("paradaMinimaS", c.paradaMinimaS(), tipo == AlertType.LONG_STOP, 30, 7200, tipo);
        parametro("sinSenalS", c.sinSenalS(), tipo == AlertType.NO_SIGNAL, 15, 3600, tipo);
    }

    private static void parametro(
            String campo,
            @Nullable Integer valor,
            boolean aplica,
            int minimo,
            int maximo,
            AlertType tipo) {
        if (!aplica) {
            if (valor != null) {
                throw new ReglaDeAlertaInvalidaException(
                        campo, "El parámetro no aplica al tipo " + tipo);
            }
            return;
        }
        if (valor == null) {
            throw new ReglaDeAlertaInvalidaException(campo, "El valor es obligatorio para " + tipo);
        }
        if (valor < minimo || valor > maximo) {
            throw new ReglaDeAlertaInvalidaException(
                    campo, "El valor debe estar entre " + minimo + " y " + maximo);
        }
    }
}
