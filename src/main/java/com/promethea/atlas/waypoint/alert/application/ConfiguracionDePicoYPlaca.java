package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertSeverity;
import com.promethea.atlas.waypoint.alert.domain.CalendarioPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.FranjaHoraria;
import com.promethea.atlas.waypoint.alert.domain.PicoYPlacaInvalidaException;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * P22: ver y guardar la configuración de pico y placa. La detección la lee con una caché corta que
 * se invalida al guardar. Si la base no responde se usa la última leída y, si nunca hubo, el fallo
 * sale: sin dato no se decide.
 */
@Service
public class ConfiguracionDePicoYPlaca {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Pattern HORA = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");
    private static final Logger LOG = LoggerFactory.getLogger(ConfiguracionDePicoYPlaca.class);

    private record Cache(ConfiguracionPicoYPlaca configuracion, Instant cargadaEn) {}

    private final PicoYPlacaStore store;
    private final ZonaDeRestriccion zona;
    private final TiposDeVehiculo tipos;
    private final ReglasDeAlerta reglas;
    private final Clock reloj;
    private final AtomicReference<@Nullable Cache> cache = new AtomicReference<>();

    public ConfiguracionDePicoYPlaca(
            PicoYPlacaStore store,
            ZonaDeRestriccion zona,
            TiposDeVehiculo tipos,
            ReglasDeAlerta reglas,
            Clock reloj) {
        this.store = store;
        this.zona = zona;
        this.tipos = tipos;
        this.reglas = reglas;
        this.reloj = reloj;
    }

    /** La guardada, recién leída: para la pantalla. */
    public Mono<ConfiguracionPicoYPlaca> actual() {
        return store.leer();
    }

    /** La guardada, con caché: para la detección, el barrido y la consulta previa. */
    public Mono<ConfiguracionPicoYPlaca> vigente() {
        return Mono.defer(
                () -> {
                    Cache anterior = cache.get();
                    Instant ahora = reloj.instant();
                    if (anterior != null && ahora.isBefore(anterior.cargadaEn().plus(VIGENCIA))) {
                        return Mono.just(anterior.configuracion());
                    }
                    Mono<ConfiguracionPicoYPlaca> leida =
                            store.leer().doOnNext(c -> cache.set(new Cache(c, ahora)));
                    if (anterior == null) {
                        return leida;
                    }
                    return leida.onErrorResume(
                            error -> {
                                LOG.warn("No se pudo releer el pico y placa", error);
                                return Mono.just(anterior.configuracion());
                            });
                });
    }

    /** {@code 422} con el campo si algo no es válido; no guarda nada en ese caso. */
    public Mono<ConfiguracionPicoYPlaca> guardar(
            CambioDePicoYPlaca cambio, @Nullable UUID usuario) {
        return Mono.defer(
                () -> {
                    ConfiguracionPicoYPlaca nueva = validada(cambio, usuario);
                    return exigirZonaActiva(nueva.geofenceId())
                            .then(exigirTipos(nueva.tiposExcluidos()))
                            .then(Mono.defer(() -> store.guardar(nueva)))
                            .then(
                                    Mono.fromSupplier(
                                            () -> {
                                                invalidar();
                                                // La severidad y el encendido los lee además la
                                                // detección por las reglas de alerta.
                                                reglas.invalidar();
                                                return nueva;
                                            }));
                });
    }

    /** Descarta la caché: la siguiente lectura va a la base. */
    public void invalidar() {
        cache.set(null);
    }

    private Mono<Void> exigirZonaActiva(@Nullable UUID geofenceId) {
        if (geofenceId == null) {
            return Mono.empty();
        }
        return zona.activa(geofenceId)
                .filter(activa -> activa)
                .switchIfEmpty(Mono.error(() -> zonaInvalida()))
                .then();
    }

    private Mono<Void> exigirTipos(List<String> codigos) {
        return Flux.fromIterable(codigos)
                .concatMap(
                        codigo ->
                                tipos.existe(codigo)
                                        .filter(existe -> existe)
                                        .switchIfEmpty(
                                                Mono.error(
                                                        () ->
                                                                new PicoYPlacaInvalidaException(
                                                                        "excludedVehicleTypes",
                                                                        "No existe el tipo de"
                                                                                + " vehículo "
                                                                                + codigo))))
                .then();
    }

    private ConfiguracionPicoYPlaca validada(CambioDePicoYPlaca cambio, @Nullable UUID usuario) {
        AlertSeverity severidad = ReglasDeAlerta.severidadDe(cambio.severity());
        UUID geocerca = geocercaDe(cambio.geofenceId());
        var calendario =
                new CalendarioPicoYPlaca(
                        franjasDe(cambio.timeRanges()), digitosDe(cambio.digitsByDay()));
        return new ConfiguracionPicoYPlaca(
                cambio.enabled(),
                severidad,
                geocerca,
                calendario,
                cambio.excludedVehicleTypes(),
                OffsetDateTime.now(reloj),
                usuario);
    }

    private static PicoYPlacaInvalidaException zonaInvalida() {
        return new PicoYPlacaInvalidaException(
                "geofenceId", "La geocerca no existe o está desactivada");
    }

    private static @Nullable UUID geocercaDe(@Nullable String texto) {
        if (texto == null) {
            return null;
        }
        try {
            return UUID.fromString(texto);
        } catch (IllegalArgumentException e) {
            throw zonaInvalida();
        }
    }

    private static List<FranjaHoraria> franjasDe(List<CambioDePicoYPlaca.Franja> franjas) {
        return franjas.stream()
                .map(f -> new FranjaHoraria(horaDe(f.start()), horaDe(f.end())))
                .toList();
    }

    private static LocalTime horaDe(String texto) {
        if (!HORA.matcher(texto).matches()) {
            throw new PicoYPlacaInvalidaException("timeRanges", "Escribe las horas así: 07:30.");
        }
        return LocalTime.parse(texto);
    }

    private static Map<DayOfWeek, Set<Integer>> digitosDe(Map<String, List<Integer>> porDia) {
        var dias = new EnumMap<DayOfWeek, Set<Integer>>(DayOfWeek.class);
        porDia.forEach(
                (nombre, digitos) -> {
                    DayOfWeek dia =
                            Arrays.stream(DayOfWeek.values())
                                    .filter(d -> d.name().equals(nombre))
                                    .findFirst()
                                    .orElseThrow(
                                            () ->
                                                    new PicoYPlacaInvalidaException(
                                                            "digitsByDay",
                                                            "Elige un día de lunes a domingo."));
                    var unicos = new HashSet<>(digitos);
                    if (unicos.size() != digitos.size()) {
                        throw new PicoYPlacaInvalidaException(
                                "digitsByDay", "No se repiten dígitos en un mismo día");
                    }
                    dias.put(dia, unicos);
                });
        return dias;
    }
}
