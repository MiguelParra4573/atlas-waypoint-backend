package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.FeriadoDuplicadoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoInvalidoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoNoEncontradoException;
import com.promethea.atlas.waypoint.common.ValidacionMultipleException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Supplier;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.reactive.TransactionalOperator;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * P22: el calendario editable de feriados y suspensiones del pico y placa. El día consultado se
 * recuerda unos segundos, porque la detección pregunta por cada posición, y cada cambio invalida.
 */
@Service
public class CalendarioDeFeriados {

    static final Duration VIGENCIA = Duration.ofSeconds(10);

    /** Los días de un año bisiesto. */
    static final int CARGA_MAXIMA = 366;

    private static final Logger LOG = LoggerFactory.getLogger(CalendarioDeFeriados.class);

    /** Qué hace una carga con las fechas que ya están. */
    private enum AlExistir {
        SKIP,
        UPDATE
    }

    private record Leido(Optional<Feriado> feriado, Instant leidoEn) {}

    private final FeriadoStore store;
    private final Clock reloj;
    private final TransactionalOperator transaccion;
    private final Map<LocalDate, Leido> cache = new ConcurrentHashMap<>();

    public CalendarioDeFeriados(
            FeriadoStore store, Clock reloj, TransactionalOperator transaccion) {
        this.store = store;
        this.reloj = reloj;
        this.transaccion = transaccion;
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

    /** Las fechas entre las dos, incluidas, que son feriado; una suspensión no cuenta. */
    public Flux<LocalDate> feriadosEntre(LocalDate desde, LocalDate hasta) {
        return store.entre(desde, hasta)
                .filter(feriado -> feriado.clase() == ClaseDeFeriado.FERIADO)
                .map(Feriado::fecha);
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

    /**
     * Carga varios días de una vez, todos o ninguno. La caché se invalida cuando la transacción ya
     * se confirmó, para que nadie vuelva a recordar lo anterior.
     *
     * @param siExiste SKIP deja las fechas que ya están; UPDATE les cambia nombre y clase
     */
    public Mono<ResumenDeCarga> cargar(List<CambioDeFeriado> filas, String siExiste) {
        return Mono.defer(
                () -> {
                    List<Feriado> nuevos = validados(filas, siExiste);
                    boolean actualiza = AlExistir.UPDATE.name().equals(siExiste);
                    return transaccion
                            .transactional(aplicar(nuevos, actualiza))
                            .doOnSuccess(resumen -> invalidar());
                });
    }

    private Mono<ResumenDeCarga> aplicar(List<Feriado> nuevos, boolean actualiza) {
        return store.enFechas(nuevos.stream().map(Feriado::fecha).toList())
                .collectMap(Feriado::fecha)
                .flatMap(
                        existentes -> {
                            List<Feriado> altas = new ArrayList<>();
                            List<Feriado> cambios = new ArrayList<>();
                            for (Feriado nuevo : nuevos) {
                                Feriado actual = existentes.get(nuevo.fecha());
                                if (actual == null) {
                                    altas.add(nuevo);
                                } else if (actualiza && cambia(actual, nuevo)) {
                                    cambios.add(
                                            actual.editar(
                                                    nuevo.fecha(), nuevo.nombre(), nuevo.clase()));
                                }
                            }
                            var resumen =
                                    new ResumenDeCarga(
                                            altas.size(),
                                            cambios.size(),
                                            nuevos.size() - altas.size() - cambios.size());
                            return Flux.fromIterable(altas)
                                    .concatWithValues(cambios.toArray(Feriado[]::new))
                                    .concatMap(store::guardar)
                                    .then(Mono.just(resumen));
                        });
    }

    private static boolean cambia(Feriado actual, Feriado nuevo) {
        return !actual.nombre().equals(nuevo.nombre()) || actual.clase() != nuevo.clase();
    }

    /** Todas las filas convertidas, o todos sus errores juntos. */
    private static List<Feriado> validados(List<CambioDeFeriado> filas, String siExiste) {
        List<ValidacionMultipleException.ErrorDeCampo> errores = new ArrayList<>();
        if (Arrays.stream(AlExistir.values()).noneMatch(v -> v.name().equals(siExiste))) {
            errores.add(
                    new ValidacionMultipleException.ErrorDeCampo(
                            "onExisting", "Elige si conservar o actualizar."));
        }
        List<Feriado> validos = new ArrayList<>();
        if (filas.isEmpty() || filas.size() > CARGA_MAXIMA) {
            errores.add(
                    new ValidacionMultipleException.ErrorDeCampo(
                            "holidays", "Carga entre 1 y " + CARGA_MAXIMA + " días."));
        } else {
            Set<LocalDate> fechas = new HashSet<>();
            for (int i = 0; i < filas.size(); i++) {
                CambioDeFeriado fila = filas.get(i);
                String prefijo = "holidays[" + i + "].";
                LocalDate fecha =
                        campo(prefijo, errores, () -> Feriado.fechaValida(fechaDe(fila.date())));
                if (fecha != null && !fechas.add(fecha)) {
                    errores.add(
                            new ValidacionMultipleException.ErrorDeCampo(
                                    prefijo + "date", "Esta fecha está repetida."));
                }
                String nombre = campo(prefijo, errores, () -> Feriado.nombreValido(fila.name()));
                ClaseDeFeriado clase = campo(prefijo, errores, () -> claseDe(fila.kind()));
                if (fecha != null && nombre != null && clase != null) {
                    validos.add(Feriado.nuevo(fecha, nombre, clase));
                }
            }
        }
        if (!errores.isEmpty()) {
            throw new ValidacionMultipleException(errores);
        }
        return validos;
    }

    /** El valor validado, o nulo tras anotar su error. */
    private static <T> @Nullable T campo(
            String prefijo,
            List<ValidacionMultipleException.ErrorDeCampo> errores,
            Supplier<T> valor) {
        try {
            return valor.get();
        } catch (FeriadoInvalidoException e) {
            errores.add(
                    new ValidacionMultipleException.ErrorDeCampo(
                            prefijo + e.campo().orElseThrow(), String.valueOf(e.getMessage())));
            return null;
        }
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
            throw new FeriadoInvalidoException("date", "Escribe una fecha válida.");
        }
    }

    private static ClaseDeFeriado claseDe(String texto) {
        return Arrays.stream(ClaseDeFeriado.values())
                .filter(clase -> clase.name().equals(texto))
                .findFirst()
                .orElseThrow(
                        () ->
                                new FeriadoInvalidoException(
                                        "kind", "Elige la clase: Feriado o Suspensión."));
    }
}
