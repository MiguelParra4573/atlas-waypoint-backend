package com.promethea.atlas.waypoint.common;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowableOfType;

import com.promethea.atlas.waypoint.fleet.domain.GeofencePurpose;
import com.promethea.atlas.waypoint.fleet.domain.InvalidActiveFilterException;
import com.promethea.atlas.waypoint.fleet.domain.InvalidPurposeFilterException;
import java.util.List;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

/** La referencia de un error va al log: el valor crudo de un filtro no puede estar en ella. */
class FiltroSinValorEnElLogTests {

    private static final String CRUDO = "x\nlinea inventada";

    @Test
    void ningunFiltroInvalidoGuardaElValorRecibido() {
        List<ThrowingCallable> filtros =
                List.of(
                        () -> ParametrosDeFiltro.texto("q", "a".repeat(101)),
                        () -> ParametrosDeFiltro.uuid("vehicleId", CRUDO),
                        () -> ParametrosDeFiltro.opcion(GeofencePurpose.class, "status", CRUDO),
                        () -> ParametrosDeFiltro.siNo("unassigned", CRUDO),
                        () -> ParametrosDeFiltro.instante("desde", CRUDO));

        for (ThrowingCallable filtro : filtros) {
            FiltroInvalidoException error =
                    catchThrowableOfType(FiltroInvalidoException.class, filtro);
            assertThat(error.referencia()).isNull();
        }
        assertThat(new InvalidPurposeFilterException().referencia()).isNull();
        assertThat(new InvalidActiveFilterException().referencia()).isNull();
    }
}
