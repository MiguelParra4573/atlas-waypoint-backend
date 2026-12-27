package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaInvalidaException;
import com.promethea.atlas.waypoint.alert.domain.ReglaPropiaNoEncontradaException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Casos de uso de las reglas propias (P18): crear, editar y borrar. Cada escritura invalida la
 * caché de {@link ReglasDeAlerta}. Que no haya dos de la misma condición para un tipo de vehículo
 * lo garantiza la base.
 */
@Service
public class ReglasPropias {

    private static final Set<AlertType> CONDICIONES =
            EnumSet.of(AlertType.SPEEDING, AlertType.LONG_STOP, AlertType.NO_SIGNAL);

    private static final int NOMBRE_MAXIMO = 120;

    private final ReglaPropiaStore store;
    private final TiposDeVehiculo tipos;
    private final ReglasDeAlerta reglas;
    private final Clock reloj;

    public ReglasPropias(
            ReglaPropiaStore store, TiposDeVehiculo tipos, ReglasDeAlerta reglas, Clock reloj) {
        this.store = store;
        this.tipos = tipos;
        this.reglas = reglas;
        this.reloj = reloj;
    }

    /** {@code 422} con el campo si algo no es válido, {@code 409} si repite condición y tipo. */
    public Mono<ReglaDeAlerta> crear(CambioDeReglaPropia cambio, @Nullable UUID usuario) {
        return Mono.defer(
                        () ->
                                validada(
                                        UUID.randomUUID(),
                                        condicionDe(cambio.type()),
                                        cambio,
                                        usuario))
                .flatMap(regla -> store.crear(regla).then(Mono.defer(() -> guardada(regla))));
    }

    /**
     * Como {@link #crear}; además {@code 404} si no es una regla propia. La condición no cambia.
     */
    public Mono<ReglaDeAlerta> editar(UUID id, CambioDeReglaPropia cambio, @Nullable UUID usuario) {
        return store.condicionDe(id)
                .switchIfEmpty(noEncontrada(id))
                .flatMap(
                        condicion -> {
                            if (!condicion.name().equals(cambio.type())) {
                                return Mono.error(
                                        new ReglaDeAlertaInvalidaException(
                                                "type",
                                                "La condición de una regla no se puede cambiar"));
                            }
                            return validada(id, condicion, cambio, usuario);
                        })
                .flatMap(
                        regla ->
                                store.actualizar(regla)
                                        .flatMap(
                                                existia ->
                                                        existia
                                                                ? guardada(regla)
                                                                : noEncontrada(id)));
    }

    /** Vuelve a regir la de fábrica. {@code 404} si no es una regla propia. */
    public Mono<Void> borrar(UUID id) {
        return store.borrar(id)
                .flatMap(
                        borrada -> {
                            if (!borrada) {
                                return noEncontrada(id);
                            }
                            reglas.invalidar();
                            return Mono.empty();
                        });
    }

    private Mono<ReglaDeAlerta> guardada(ReglaDeAlerta regla) {
        reglas.invalidar();
        return Mono.just(regla);
    }

    private static <T> Mono<T> noEncontrada(UUID id) {
        return Mono.error(() -> new ReglaPropiaNoEncontradaException(id));
    }

    private Mono<ReglaDeAlerta> validada(
            UUID id, AlertType condicion, CambioDeReglaPropia cambio, @Nullable UUID usuario) {
        String nombre = nombreDe(cambio.name());
        CambioDeRegla valores = cambio.regla();
        AlertSeverity severidad = ReglasDeAlerta.severidadDe(valores.severity());
        ReglasDeAlerta.validarParametros(condicion, valores);
        List<String> codigos = codigosDe(cambio.vehicleTypes());
        var regla =
                new ReglaDeAlerta(
                        condicion,
                        valores.enabled(),
                        severidad,
                        valores.lecturasDeExceso(),
                        valores.paradaMinimaS(),
                        valores.limiteGlobalKmh(),
                        valores.sinSenalS(),
                        OffsetDateTime.now(reloj),
                        usuario,
                        id,
                        nombre,
                        codigos);
        return Flux.fromIterable(codigos)
                .concatMap(
                        codigo ->
                                tipos.existe(codigo)
                                        .filter(existe -> existe)
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                tiposInvalidos(
                                                                        "No existe el tipo de"
                                                                                + " vehículo "
                                                                                + codigo))))
                .then(Mono.just(regla));
    }

    private static AlertType condicionDe(@Nullable String tipo) {
        return CONDICIONES.stream()
                .filter(c -> c.name().equals(tipo))
                .findFirst()
                .orElseThrow(
                        () ->
                                new ReglaDeAlertaInvalidaException(
                                        "type",
                                        "Una regla propia solo puede ser de exceso de velocidad,"
                                                + " parada prolongada o sin señal."));
    }

    private static String nombreDe(@Nullable String nombre) {
        String limpio = nombre == null ? "" : nombre.strip();
        if (limpio.length() > NOMBRE_MAXIMO
                || limpio.codePoints().noneMatch(Character::isLetterOrDigit)) {
            throw new ReglaDeAlertaInvalidaException(
                    "name",
                    "El nombre debe tener de 1 a 120 caracteres, con al menos una letra o número");
        }
        return limpio;
    }

    /** Sin repetidos y ordenados: dos altas simultáneas insertan en el mismo orden. */
    private static List<String> codigosDe(@Nullable List<@Nullable String> codigos) {
        if (codigos == null || codigos.isEmpty() || codigos.stream().anyMatch(Objects::isNull)) {
            throw tiposInvalidos("Elige al menos un tipo de vehículo.");
        }
        return codigos.stream().map(Objects::requireNonNull).distinct().sorted().toList();
    }

    private static ReglaDeAlertaInvalidaException tiposInvalidos(String mensaje) {
        return new ReglaDeAlertaInvalidaException("vehicleTypes", mensaje);
    }
}
