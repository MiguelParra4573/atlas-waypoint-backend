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
import java.util.List;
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
 * Las reglas de alerta vigentes (P18), con una caché corta en memoria que se invalida al guardar o
 * borrar. Las reglas y la detección preguntan aquí en vez de leer {@code application.properties}:
 * cambiar un umbral surte efecto sin reiniciar. También decide cuál rige para un vehículo: la
 * propia activa de su tipo o, si no hay, la de fábrica.
 *
 * <p>Si la base no responde al releer, se sigue con la última caché; si nunca hubo, con los valores
 * sembrados ({@link ReglaDeAlerta#porDefecto}).
 */
@Service
public class ReglasDeAlerta {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(ReglasDeAlerta.class);

    private record Cache(
            Map<AlertType, ReglaDeAlerta> fabrica, List<ReglaDeAlerta> propias, Instant cargadaEn) {

        ReglaDeAlerta deFabrica(AlertType tipo) {
            return fabrica.getOrDefault(tipo, ReglaDeAlerta.porDefecto(tipo));
        }
    }

    private final ReglaDeAlertaStore store;
    private final TiposDeVehiculo tipos;
    private final Clock reloj;
    private final AtomicReference<@Nullable Cache> cache = new AtomicReference<>();

    public ReglasDeAlerta(ReglaDeAlertaStore store, TiposDeVehiculo tipos, Clock reloj) {
        this.store = store;
        this.tipos = tipos;
        this.reloj = reloj;
    }

    /** La regla de fábrica de un tipo. */
    public Mono<ReglaDeAlerta> de(AlertType tipo) {
        return vigentes().map(actual -> actual.deFabrica(tipo));
    }

    /**
     * La regla que rige para ese vehículo: la propia activa de esa condición que incluya su tipo de
     * vehículo; si no hay, la de fábrica. El tipo del vehículo solo se consulta cuando hay reglas
     * propias activas de esa condición.
     */
    public Mono<ReglaDeAlerta> vigente(AlertType condicion, UUID vehicleId) {
        return vigentes()
                .flatMap(
                        actual -> {
                            ReglaDeAlerta fabrica = actual.deFabrica(condicion);
                            List<ReglaDeAlerta> activas =
                                    actual.propias().stream()
                                            .filter(r -> r.type() == condicion && r.enabled())
                                            .toList();
                            return activas.isEmpty()
                                    ? Mono.just(fabrica)
                                    : propiaDe(vehicleId, activas).defaultIfEmpty(fabrica);
                        });
    }

    /** Las de fábrica en el orden de {@link AlertType} y luego las propias por nombre. */
    public Flux<ReglaDeAlerta> todas() {
        return vigentes()
                .flatMapMany(
                        actual ->
                                Flux.fromArray(AlertType.values())
                                        .filter(tipo -> !tipo.soloDeReglaPropia())
                                        .map(actual::deFabrica)
                                        .concatWithValues(
                                                actual.propias().toArray(ReglaDeAlerta[]::new)));
    }

    /** Las propias activas de las condiciones sin regla de fábrica, con la caché. */
    public Mono<List<ReglaDeAlerta>> activasSinFabrica() {
        return vigentes()
                .map(
                        actual ->
                                actual.propias().stream()
                                        .filter(r -> r.enabled() && r.type().soloDeReglaPropia())
                                        .toList());
    }

    private Mono<ReglaDeAlerta> propiaDe(UUID vehicleId, List<ReglaDeAlerta> activas) {
        return tipos.delVehiculo(vehicleId)
                .flatMap(
                        codigo ->
                                Mono.justOrEmpty(
                                        activas.stream()
                                                .filter(r -> r.vehicleTypes().contains(codigo))
                                                .findFirst()))
                .onErrorResume(
                        error -> {
                            LOG.warn(
                                    "No se pudo leer el tipo del vehículo; rige la de fábrica",
                                    error);
                            return Mono.empty();
                        });
    }

    /**
     * Valida y guarda la regla de fábrica de un tipo; invalida la caché. {@code 404} si el tipo no
     * existe o no tiene regla de fábrica, {@code 422} con el campo si algún valor está fuera de
     * rango o no es del tipo.
     */
    public Mono<ReglaDeAlerta> actualizar(
            String tipo, CambioDeRegla cambio, @Nullable UUID usuario) {
        return Mono.defer(
                () -> {
                    AlertType type = tipoDe(tipo);
                    if (type.soloDeReglaPropia()) {
                        throw new ReglaDeAlertaNoEncontradaException(type);
                    }
                    // Por aquí se activaría sin zona: tiene su propia ruta, que la valida.
                    if (type == AlertType.PICO_Y_PLACA) {
                        throw new ReglaDeAlertaInvalidaException(
                                "type",
                                "La regla de pico y placa se edita en su apartado Pico y placa.");
                    }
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
                                    usuario,
                                    null,
                                    null,
                                    List.of());
                    return store.guardar(regla).doOnSuccess(guardada -> invalidar());
                });
    }

    /** Descarta la caché: la siguiente lectura va a la base. */
    public void invalidar() {
        cache.set(null);
    }

    private Mono<Cache> vigentes() {
        Cache actual = cache.get();
        Instant ahora = reloj.instant();
        if (actual != null && ahora.isBefore(actual.cargadaEn().plus(VIGENCIA))) {
            return Mono.just(actual);
        }
        return store.listar()
                .collectList()
                .map(
                        leidas -> {
                            var fabrica = new EnumMap<AlertType, ReglaDeAlerta>(AlertType.class);
                            leidas.stream()
                                    .filter(ReglaDeAlerta::deFabrica)
                                    .forEach(r -> fabrica.put(r.type(), r));
                            var propias = leidas.stream().filter(r -> !r.deFabrica()).toList();
                            var nueva = new Cache(fabrica, propias, ahora);
                            cache.set(nueva);
                            return nueva;
                        })
                .onErrorResume(
                        error -> {
                            LOG.warn(
                                    "No se pudo leer alert_rule_config; se usa la última caché",
                                    error);
                            return Mono.just(
                                    actual != null
                                            ? actual
                                            : new Cache(Map.of(), List.of(), ahora));
                        });
    }

    private static AlertType tipoDe(String tipo) {
        return Arrays.stream(AlertType.values())
                .filter(t -> t.name().equals(tipo))
                .findFirst()
                .orElseThrow(() -> new ReglaDeAlertaNoEncontradaException(tipo));
    }

    static AlertSeverity severidadDe(@Nullable String severidad) {
        return Arrays.stream(AlertSeverity.values())
                .filter(s -> s.name().equals(severidad))
                .findFirst()
                .orElseThrow(
                        () ->
                                new ReglaDeAlertaInvalidaException(
                                        "severity", "Elige la severidad: Baja, Media o Alta."));
    }

    static void validarParametros(AlertType tipo, CambioDeRegla c) {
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
                        campo, "Este dato no se usa en las alertas de " + nombreDe(tipo) + ".");
            }
            return;
        }
        if (valor == null) {
            throw new ReglaDeAlertaInvalidaException(
                    campo, "Indica un valor para las alertas de " + nombreDe(tipo) + ".");
        }
        if (valor < minimo || valor > maximo) {
            throw new ReglaDeAlertaInvalidaException(
                    campo, "El valor debe estar entre " + minimo + " y " + maximo);
        }
    }

    private static String nombreDe(AlertType tipo) {
        return switch (tipo) {
            case SPEEDING -> "exceso de velocidad";
            case GEOFENCE_EXIT -> "salida de zona";
            case LONG_STOP -> "parada prolongada";
            case NO_SIGNAL -> "falta de señal";
            case DELIVERY_DELAYED -> "entrega retrasada";
            case PICO_Y_PLACA -> "pico y placa";
            case ZONE_ENTRY -> "entrada a una zona";
            case OFF_HOURS -> "movimiento fuera de horario";
        };
    }
}
