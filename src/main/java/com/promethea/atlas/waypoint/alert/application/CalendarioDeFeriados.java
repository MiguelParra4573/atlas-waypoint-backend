package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.FeriadoDuplicadoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoInvalidoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoNoEncontradoException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * P22: el calendario editable de feriados y suspensiones del pico y placa. El día consultado se
 * recuerda unos segundos, porque la detección pregunta por cada posición, y cada cambio invalida.
 */
@Service
public class CalendarioDeFeriados {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    private static final Logger LOG = LoggerFactory.getLogger(CalendarioDeFeriados.class);

    private record Leido(Optional<Feriado> feriado, Instant leidoEn) {}

    private final FeriadoStore store;
    private final Clock reloj;
    private final Map<LocalDate, Leido> cache = new ConcurrentHashMap<>();

    public CalendarioDeFeriados(FeriadoStore store, Clock reloj) {
        this.store = store;
        this.reloj = reloj;
    }

    /**
     * El feriado o la suspensión de esa fecha; vacío si es un día corriente. Si la base falla vale
     * lo último leído de ese día; si nunca se leyó, el fallo sale.
     */
    public Mono<Feriado> delDia(LocalDate fecha) {
        return Mono.defer(
                        () -> {
                            Leido anterior = cache.get(fecha);
                            Instant ahora = reloj.instant();
                            if (anterior != null
                                    && ahora.isBefore(anterior.leidoEn().plus(VIGENCIA))) {
                                return Mono.just(anterior.feriado());
                            }
                            Mono<Optional<Feriado>> leido =
                                    store.buscarPorFecha(fecha)
                                            .map(Optional::of)
                                            .defaultIfEmpty(Optional.empty())
                                            .doOnNext(f -> cache.put(fecha, new Leido(f, ahora)));
                            if (anterior == null) {
                                return leido;
                            }
                            return leido.onErrorResume(
                                    error -> {
                                        LOG.warn("No se pudo releer el calendario", error);
                                        return Mono.just(anterior.feriado());
                                    });
                        })
                .flatMap(Mono::justOrEmpty);
    }

    /** Descarta la caché: la siguiente lectura va a la base. */
    public void invalidar() {
        cache.clear();
    }

    /** Los de un año; sin año, el actual en Ecuador. */
    public Flux<Feriado> delAnio(@Nullable String anio) {
        return Flux.defer(
                () -> {
                    int year =
                            anio == null
                                    ? LocalDate.ofInstant(reloj.instant(), Feriado.ZONA).getYear()
                                    : anioValido(anio);
                    return store.entre(LocalDate.of(year, 1, 1), LocalDate.of(year, 12, 31));
                });
    }

    @Transactional
    public Mono<Feriado> crear(CambioDeFeriado cambio) {
        return Mono.defer(
                () -> {
                    Feriado nuevo =
                            Feriado.nuevo(
                                    fechaDe(cambio.date()), cambio.name(), claseDe(cambio.kind()));
                    return store.buscarPorFecha(nuevo.fecha())
                            .flatMap(
                                    otro ->
                                            Mono.<Feriado>error(
                                                    new FeriadoDuplicadoException(nuevo.fecha())))
                            .switchIfEmpty(Mono.defer(() -> store.guardar(nuevo)))
                            .doOnSuccess(guardado -> invalidar());
                });
    }

    @Transactional
    public Mono<Feriado> editar(UUID id, CambioDeFeriado cambio) {
        return existente(id)
                .map(
                        actual ->
                                actual.editar(
                                        fechaDe(cambio.date()),
                                        cambio.name(),
                                        claseDe(cambio.kind())))
                .flatMap(
                        editado ->
                                store.buscarPorFecha(editado.fecha())
                                        .filter(otro -> !id.equals(otro.id()))
                                        .flatMap(
                                                otro ->
                                                        Mono.<Feriado>error(
                                                                new FeriadoDuplicadoException(
                                                                        editado.fecha())))
                                        .switchIfEmpty(Mono.defer(() -> store.guardar(editado))))
                .doOnSuccess(guardado -> invalidar());
    }

    @Transactional
    public Mono<Void> borrar(UUID id) {
        return existente(id).flatMap(feriado -> store.borrar(id)).doOnSuccess(v -> invalidar());
    }

    private Mono<Feriado> existente(UUID id) {
        return store.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new FeriadoNoEncontradoException(id)));
    }

    private static int anioValido(String texto) {
        if (texto.matches("\\d{4}")) {
            int anio = Integer.parseInt(texto);
            if (anio >= Feriado.ANIO_MINIMO && anio <= Feriado.ANIO_MAXIMO) {
                return anio;
            }
        }
        throw new FeriadoInvalidoException(
                "year",
                "El año debe estar entre " + Feriado.ANIO_MINIMO + " y " + Feriado.ANIO_MAXIMO);
    }

    private static LocalDate fechaDe(String texto) {
        try {
            return LocalDate.parse(texto);
        } catch (DateTimeException e) {
            throw new FeriadoInvalidoException("date", "La fecha debe ser AAAA-MM-DD y existir");
        }
    }

    private static ClaseDeFeriado claseDe(String texto) {
        return Arrays.stream(ClaseDeFeriado.values())
                .filter(clase -> clase.name().equals(texto))
                .findFirst()
                .orElseThrow(
                        () ->
                                new FeriadoInvalidoException(
                                        "kind", "La clase debe ser FERIADO o SUSPENSION"));
    }
}
