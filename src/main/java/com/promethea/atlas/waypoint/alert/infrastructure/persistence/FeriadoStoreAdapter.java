package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.FeriadoStore;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.FeriadoDuplicadoException;
import com.promethea.atlas.waypoint.common.AuditInfo;
import java.time.LocalDate;
import java.util.Collection;
import java.util.Objects;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Adaptador de {@link FeriadoStore} sobre {@code holiday}. */
@Component
public class FeriadoStoreAdapter implements FeriadoStore {

    private final HolidayRepository repositorio;

    public FeriadoStoreAdapter(HolidayRepository repositorio) {
        this.repositorio = repositorio;
    }

    @Override
    public Flux<Feriado> entre(LocalDate desde, LocalDate hasta) {
        return repositorio
                .findByDateBetweenOrderByDate(desde, hasta)
                .map(FeriadoStoreAdapter::aDominio);
    }

    @Override
    public Mono<Feriado> buscarPorId(UUID id) {
        return repositorio.findById(id).map(FeriadoStoreAdapter::aDominio);
    }

    @Override
    public Mono<Feriado> buscarPorFecha(LocalDate fecha) {
        return repositorio.findByDate(fecha).map(FeriadoStoreAdapter::aDominio);
    }

    @Override
    public Flux<Feriado> enFechas(Collection<LocalDate> fechas) {
        return repositorio.findByDateIn(fechas).map(FeriadoStoreAdapter::aDominio);
    }

    @Override
    public Mono<Feriado> guardar(Feriado feriado) {
        return repositorio
                .save(aFila(feriado))
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new FeriadoDuplicadoException(feriado.fecha()))
                .map(FeriadoStoreAdapter::aDominio);
    }

    @Override
    public Mono<Void> borrar(UUID id) {
        return repositorio.deleteById(id);
    }

    private static Feriado aDominio(HolidayRow fila) {
        return new Feriado(
                Objects.requireNonNull(fila.id(), "Una fila leída siempre tiene id"),
                fila.date(),
                fila.name(),
                fila.kind(),
                new AuditInfo(
                        fila.createdAt(), fila.createdBy(), fila.updatedAt(), fila.updatedBy()));
    }

    private static HolidayRow aFila(Feriado feriado) {
        AuditInfo auditoria = feriado.auditoria();
        return new HolidayRow(
                feriado.id(),
                feriado.fecha(),
                feriado.nombre(),
                feriado.clase(),
                auditoria.createdAt(),
                auditoria.createdBy(),
                auditoria.updatedBy(),
                auditoria.updatedAt());
    }
}
