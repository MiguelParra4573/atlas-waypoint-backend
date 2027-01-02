package com.promethea.atlas.waypoint.delivery.infrastructure.alert;

import com.promethea.atlas.waypoint.alert.application.CalendarioDeFeriados;
import com.promethea.atlas.waypoint.delivery.application.Feriados;
import java.time.LocalDate;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;

@Component
public class FeriadosAdapter implements Feriados {

    private final CalendarioDeFeriados calendario;

    public FeriadosAdapter(CalendarioDeFeriados calendario) {
        this.calendario = calendario;
    }

    @Override
    public Flux<LocalDate> entre(LocalDate desde, LocalDate hasta) {
        return calendario.feriadosEntre(desde, hasta);
    }
}
