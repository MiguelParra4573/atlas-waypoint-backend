package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

public interface WorkScheduleStore {

    /** Los guardados: el general primero, si existe, y luego los de cada centro por nombre. */
    Flux<WorkSchedule> listar();

    /** El del centro si tiene uno propio; si no, el general. Vacío si no hay ninguno guardado. */
    Mono<WorkSchedule> vigente(@Nullable UUID centerId);

    /** Crea o reemplaza el del mismo centro (o el general). Necesita una transacción abierta. */
    Mono<Void> guardar(WorkSchedule horario);

    Mono<Void> borrarDeCentro(UUID centerId);
}
