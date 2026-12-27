package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.FeriadoDuplicadoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoInvalidoException;
import com.promethea.atlas.waypoint.alert.domain.FeriadoNoEncontradoException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** P22: el calendario editable de feriados y suspensiones del pico y placa. */
@Service
public class CalendarioDeFeriados {

    private final FeriadoStore store;
    private final Clock reloj;

    public CalendarioDeFeriados(FeriadoStore store, Clock reloj) {
        this.store = store;
        this.reloj = reloj;
    }

    /** El feriado o la suspensión de esa fecha; vacío si es un día corriente. */
    public Mono<Feriado> delDia(LocalDate fecha) {
        return store.buscarPorFecha(fecha);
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
                            .switchIfEmpty(Mono.defer(() -> store.guardar(nuevo)));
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
                                        .switchIfEmpty(Mono.defer(() -> store.guardar(editado))));
    }

    @Transactional
    public Mono<Void> borrar(UUID id) {
        return existente(id).flatMap(feriado -> store.borrar(id));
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
