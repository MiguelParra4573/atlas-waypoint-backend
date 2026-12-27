package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import java.time.LocalDate;
import java.util.Collection;
import java.util.UUID;
import org.springframework.data.repository.reactive.ReactiveCrudRepository;
import org.springframework.stereotype.Repository;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Repository
public interface HolidayRepository extends ReactiveCrudRepository<HolidayRow, UUID> {

    Flux<HolidayRow> findByDateBetweenOrderByDate(LocalDate desde, LocalDate hasta);

    Mono<HolidayRow> findByDate(LocalDate date);

    Flux<HolidayRow> findByDateIn(Collection<LocalDate> fechas);
}
