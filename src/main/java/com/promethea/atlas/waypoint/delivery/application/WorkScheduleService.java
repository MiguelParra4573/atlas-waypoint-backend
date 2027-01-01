package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.delivery.domain.DistributionCenterNotFoundException;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import java.util.ArrayList;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Horario de trabajo: el general de la empresa y las excepciones por centro (P23, G-WPT-064). */
@Service
public class WorkScheduleService {

    private final WorkScheduleStore horarios;
    private final DistributionCenterStore centros;

    public WorkScheduleService(WorkScheduleStore horarios, DistributionCenterStore centros) {
        this.horarios = horarios;
        this.centros = centros;
    }

    /** El general siempre va primero; si no hay ninguno guardado, son los valores iniciales. */
    public Flux<WorkSchedule> listar() {
        return horarios.listar()
                .collectList()
                .flatMapIterable(
                        guardados -> {
                            if (!guardados.isEmpty() && guardados.get(0).centerId() == null) {
                                return guardados;
                            }
                            var conGeneral = new ArrayList<WorkSchedule>();
                            conGeneral.add(WorkSchedule.inicial());
                            conGeneral.addAll(guardados);
                            return conGeneral;
                        });
    }

    /** El horario que rige hoy para un centro: el suyo o, si no tiene, el general. */
    public Mono<WorkSchedule> vigente(@Nullable UUID centerId) {
        return horarios.vigente(centerId).defaultIfEmpty(WorkSchedule.inicial());
    }

    @Transactional
    public Mono<WorkSchedule> guardar(WorkSchedule horario) {
        UUID centro = horario.centerId();
        Mono<Void> comprobado = centro == null ? Mono.empty() : centroExistente(centro);
        return comprobado.then(Mono.defer(() -> horarios.guardar(horario))).thenReturn(horario);
    }

    /** Quitar la excepción de un centro lo devuelve al general; si no tenía, no cambia nada. */
    public Mono<Void> volverAlGeneral(UUID centerId) {
        return centroExistente(centerId).then(Mono.defer(() -> horarios.borrarDeCentro(centerId)));
    }

    private Mono<Void> centroExistente(UUID id) {
        return centros.buscarPorId(id)
                .switchIfEmpty(Mono.error(() -> new DistributionCenterNotFoundException(id)))
                .then();
    }
}
