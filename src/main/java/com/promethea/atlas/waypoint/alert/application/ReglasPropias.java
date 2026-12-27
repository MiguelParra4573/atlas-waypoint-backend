package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Horario;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlertaInvalidaException;
import com.promethea.atlas.waypoint.alert.domain.ReglaPropiaNoEncontradaException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Arrays;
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
 * caché de {@link ReglasDeAlerta}. Que no haya dos de velocidad, parada o señal para un tipo de
 * vehículo lo garantiza la base; de zona y fuera de horario puede haber varias.
 */
@Service
public class ReglasPropias {

    private static final Set<AlertType> CONDICIONES =
            EnumSet.of(
                    AlertType.SPEEDING,
                    AlertType.LONG_STOP,
                    AlertType.NO_SIGNAL,
                    AlertType.ZONE_ENTRY,
                    AlertType.OFF_HOURS);

    private static final int NOMBRE_MAXIMO = 120;

    private final ReglaPropiaStore store;
    private final TiposDeVehiculo tipos;
    private final ReglasDeAlerta reglas;
    private final ZonaDeRestriccion zona;
    private final Clock reloj;

    public ReglasPropias(
            ReglaPropiaStore store,
            TiposDeVehiculo tipos,
            ReglasDeAlerta reglas,
            ZonaDeRestriccion zona,
            Clock reloj) {
        this.store = store;
        this.tipos = tipos;
        this.reglas = reglas;
        this.zona = zona;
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
                                        usuario,
                                        Mono.empty()))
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
                            return validada(
                                    id,
                                    condicion,
                                    cambio,
                                    usuario,
                                    Mono.defer(() -> store.geocercaDe(id)));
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
            UUID id,
            AlertType condicion,
            CambioDeReglaPropia cambio,
            @Nullable UUID usuario,
            Mono<UUID> geocercaActual) {
        String nombre = nombreDe(cambio.name());
        CambioDeRegla valores = cambio.regla();
        AlertSeverity severidad = ReglasDeAlerta.severidadDe(valores.severity());
        ReglasDeAlerta.validarParametros(condicion, valores);
        List<String> codigos = codigosDe(cambio.vehicleTypes());
        UUID geocerca = geocercaDe(condicion, cambio.geofenceId());
        Horario horario = horarioDe(condicion, cambio.horario());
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
                        codigos,
                        geocerca,
                        horario);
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
                .then(exigirZonaActiva(regla, geocercaActual))
                .then(Mono.just(regla));
    }

    /**
     * La zona tiene que estar activa si la regla queda encendida o cambia de geocerca. Apagar o
     * renombrar una regla apagada sin cambiarla vale aunque la zona ya no sirva.
     */
    private Mono<Void> exigirZonaActiva(ReglaDeAlerta regla, Mono<UUID> geocercaActual) {
        UUID geocerca = regla.geofenceId();
        if (geocerca == null) {
            return Mono.empty();
        }
        Mono<Boolean> apagadaSinCambiarla =
                regla.enabled()
                        ? Mono.just(false)
                        : geocercaActual.map(geocerca::equals).defaultIfEmpty(false);
        return apagadaSinCambiarla
                .flatMap(vale -> vale ? Mono.just(true) : zona.activa(geocerca))
                .filter(activa -> activa)
                .switchIfEmpty(Mono.error(() -> zonaInexistente()))
                .then();
    }

    private static @Nullable UUID geocercaDe(AlertType condicion, @Nullable String texto) {
        if (condicion != AlertType.ZONE_ENTRY) {
            if (texto != null) {
                throw new ReglaDeAlertaInvalidaException(
                        "geofenceId",
                        "La geocerca solo se usa en las reglas de entrada a una zona.");
            }
            return null;
        }
        if (texto == null) {
            throw new ReglaDeAlertaInvalidaException("geofenceId", "Elige la geocerca de la zona.");
        }
        try {
            return UUID.fromString(texto);
        } catch (IllegalArgumentException e) {
            throw zonaInexistente();
        }
    }

    private static ReglaDeAlertaInvalidaException zonaInexistente() {
        return new ReglaDeAlertaInvalidaException(
                "geofenceId", "La geocerca no existe o está desactivada.");
    }

    private static @Nullable Horario horarioDe(
            AlertType condicion, @Nullable CambioDeHorario horario) {
        if (horario == null) {
            if (condicion == AlertType.OFF_HOURS) {
                throw new ReglaDeAlertaInvalidaException(
                        "horario",
                        "Indica el horario para las alertas de movimiento fuera de horario.");
            }
            return null;
        }
        if (!condicion.soloDeReglaPropia()) {
            throw new ReglaDeAlertaInvalidaException(
                    "horario",
                    "El horario solo se usa en la entrada a una zona y en el movimiento fuera de"
                            + " horario.");
        }
        return new Horario(
                diasDe(horario.days()),
                horaDe("horario.start", horario.start()),
                horaDe("horario.end", horario.end()));
    }

    private static Set<DayOfWeek> diasDe(@Nullable List<@Nullable String> nombres) {
        Set<DayOfWeek> dias = EnumSet.noneOf(DayOfWeek.class);
        if (nombres == null) {
            return dias;
        }
        for (String nombre : nombres) {
            dias.add(
                    Arrays.stream(DayOfWeek.values())
                            .filter(d -> d.name().equals(nombre))
                            .findFirst()
                            .orElseThrow(
                                    () ->
                                            new ReglaDeAlertaInvalidaException(
                                                    "horario.days",
                                                    "Elige un día de lunes a domingo.")));
        }
        return dias;
    }

    private static LocalTime horaDe(String campo, @Nullable String texto) {
        if (texto == null || !ConfiguracionDePicoYPlaca.HORA.matcher(texto).matches()) {
            throw new ReglaDeAlertaInvalidaException(
                    campo, "Indica la hora con horas y minutos, por ejemplo 18:30.");
        }
        return LocalTime.parse(texto);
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
                                                + " parada prolongada, sin señal, entrada a una"
                                                + " zona o movimiento fuera de horario."));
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
