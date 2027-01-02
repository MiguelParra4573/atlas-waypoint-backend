package com.promethea.atlas.waypoint.delivery.application;

import java.time.LocalDate;
import reactor.core.publisher.Flux;

/** Puerto de salida hacia el calendario de feriados. */
public interface Feriados {

    /** Las fechas no laborables por feriado entre las dos, incluidas. */
    Flux<LocalDate> entre(LocalDate desde, LocalDate hasta);
}
