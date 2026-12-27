package com.promethea.atlas.waypoint.alert.application;

import static com.promethea.atlas.waypoint.alert.application.PicoYPlacaDePrueba.ZONA;
import static com.promethea.atlas.waypoint.alert.application.PicoYPlacaDePrueba.config;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.alert.application.ResumenPicoYPlaca.Motivo;
import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.PicoYPlacaInvalidaException;
import com.promethea.atlas.waypoint.fleet.domain.ExencionPicoPlaca;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;
import org.junit.jupiter.api.Test;
import reactor.test.StepVerifier;

class ConsultaDePicoYPlacaTests {

    private static final LocalDate LUNES = LocalDate.of(2026, 12, 14);

    private final PicoYPlacaDePrueba mundo = new PicoYPlacaDePrueba();
    private final ConsultaDePicoYPlaca consulta =
            new ConsultaDePicoYPlaca(
                    mundo.configuracion, mundo.feriados, mundo.vehiculos, mundo.reloj);

    private ResumenPicoYPlaca de(String fecha) {
        return Objects.requireNonNull(consulta.del(fecha).block());
    }

    @Test
    void elLunesListaLosDigitosFranjasYVehiculos() {
        ResumenPicoYPlaca resumen = de("2026-12-14");

        assertThat(resumen.aplica()).isTrue();
        assertThat(resumen.digitos()).containsExactly(1, 2);
        assertThat(resumen.franjas()).hasSize(2);
        assertThat(resumen.vehiculos())
                .extracting(VehiculoVigilado::placa)
                .containsExactly("PBA1231");
    }

    @Test
    void sinFechaEsHoyEnEcuadorAunqueEnUtcSeaManana() {
        mundo.ahora.set(Instant.parse("2026-12-15T03:00:00Z"));

        assertThat(de(null).fecha()).isEqualTo(LUNES);
    }

    @Test
    void elExentoElExcluidoElDeOtroDigitoYElDadoDeBajaNoSalen() {
        mundo.vehiculo("PBA1231", "VAN", true, new ExencionPicoPlaca("Salud", LUNES));
        assertThat(de("2026-12-14").vehiculos()).isEmpty();
        // La exención ya venció el lunes siguiente.
        assertThat(de("2026-12-21").vehiculos()).hasSize(1);

        mundo.vehiculo("PBA1233", "VAN", true, null);
        assertThat(de("2026-12-14").vehiculos()).isEmpty();

        mundo.vehiculo("PBA1231", "VAN", false, null);
        assertThat(de("2026-12-14").vehiculos()).isEmpty();

        mundo.vehiculo("PBA1231", "VAN", true, null);
        mundo.configurada(config(true, ZONA, List.of("VAN")));
        mundo.configuracion.invalidar();
        ResumenPicoYPlaca excluido = de("2026-12-14");
        assertThat(excluido.aplica()).isTrue();
        assertThat(excluido.vehiculos()).isEmpty();
    }

    @Test
    void finDeSemanaFeriadoYSuspensionDicenPorQueNo() {
        mundo.esFeriado(Feriado.nuevo(LUNES, "Fiesta", ClaseDeFeriado.FERIADO));
        mundo.esFeriado(Feriado.nuevo(LUNES.plusDays(1), "Paro", ClaseDeFeriado.SUSPENSION));

        sinRestriccion(de("2026-12-19"), Motivo.WEEKEND_OR_FREE_DAY, null);
        sinRestriccion(de("2026-12-14"), Motivo.HOLIDAY, "Fiesta");
        sinRestriccion(de("2026-12-15"), Motivo.SUSPENSION, "Paro");
    }

    @Test
    void apagadaNoAplica() {
        mundo.configurada(config(false, null, List.of()));

        ResumenPicoYPlaca resumen = de("2026-12-14");

        sinRestriccion(resumen, Motivo.DISABLED, null);
        assertThat(resumen.enabled()).isFalse();
    }

    private static void sinRestriccion(ResumenPicoYPlaca r, Motivo motivo, String feriado) {
        assertThat(r.aplica()).isFalse();
        assertThat(r.motivo()).isEqualTo(motivo);
        assertThat(r.feriado()).isEqualTo(feriado);
        assertThat(r.digitos()).isEmpty();
        assertThat(r.franjas()).isEmpty();
        assertThat(r.vehiculos()).isEmpty();
    }

    @Test
    void rechazaUnaFechaQueNoEs() {
        for (String fecha : new String[] {"", "hoy", "2027-02-29", "2027-1-1", "14/12/2026"}) {
            StepVerifier.create(consulta.del(fecha)).verifyError(PicoYPlacaInvalidaException.class);
        }
    }
}
