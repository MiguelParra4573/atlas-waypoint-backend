package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Feriado;
import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Puerto de persistencia del calendario de feriados. */
public interface FeriadoStore {

    /** Los días entre las dos fechas, incluidas, ordenados por fecha. */
    Flux<Feriado> entre(LocalDate desde, LocalDate hasta);

    Mono<Feriado> buscarPorId(UUID id);

    Mono<Feriado> buscarPorFecha(LocalDate fecha);

    /** Los que ya hay en cualquiera de esas fechas, en una sola consulta. */
    Flux<Feriado> enFechas(Collection<LocalDate> fechas);

    /** Inserta o actualiza; una fecha ya ocupada es un conflicto. */
    Mono<Feriado> guardar(Feriado feriado);

    Mono<Void> borrar(UUID id);
}
