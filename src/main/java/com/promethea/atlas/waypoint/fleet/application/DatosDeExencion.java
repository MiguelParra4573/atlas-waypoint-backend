package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import java.time.LocalDate;
import org.jspecify.annotations.Nullable;

/** La exención que se pide al dar de alta o editar un vehículo. */
public record DatosDeExencion(String reason, @Nullable LocalDate validUntil) {

    ExencionPicoPlaca aDominio() {
        return new ExencionPicoPlaca(reason, validUntil);
    }
}
