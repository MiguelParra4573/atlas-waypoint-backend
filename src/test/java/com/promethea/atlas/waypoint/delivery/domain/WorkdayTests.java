package com.promethea.atlas.waypoint.delivery.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;

class WorkdayTests {

    private static final OffsetDateTime SALIDA = OffsetDateTime.parse("2027-01-04T09:00:00-05:00");

    @Test
    void soloAdmiteLasTransicionesDeLaFicha() {
        assertThat(destinos(WorkdayStatus.DRAFT))
                .containsExactlyInAnyOrder(WorkdayStatus.CONFIRMED, WorkdayStatus.CANCELLED);
        assertThat(destinos(WorkdayStatus.CONFIRMED))
                .containsExactlyInAnyOrder(
                        WorkdayStatus.DRAFT, WorkdayStatus.CANCELLED, WorkdayStatus.IN_PROGRESS);
        assertThat(destinos(WorkdayStatus.IN_PROGRESS)).containsExactly(WorkdayStatus.CLOSED);
        assertThat(destinos(WorkdayStatus.CLOSED)).isEmpty();
        assertThat(destinos(WorkdayStatus.CANCELLED)).isEmpty();
    }

    private static Set<WorkdayStatus> destinos(WorkdayStatus estado) {
        var destinos = EnumSet.allOf(WorkdayStatus.class);
        destinos.removeIf(destino -> !estado.admite(destino));
        return destinos;
    }

    @Test
    void saleYSeCierraConSusHoras() {
        Workday enCurso = jornada(null, null).confirmada().iniciada(SALIDA, true);
        Workday cerrada = enCurso.cerrada(SALIDA.plusHours(6));

        assertThat(cerrada.status()).isEqualTo(WorkdayStatus.CLOSED);
        assertThat(cerrada.departedAt()).isEqualTo(SALIDA);
        assertThat(cerrada.departureEstimated()).isTrue();
        assertThat(cerrada.closedAt()).isEqualTo(SALIDA.plusHours(6));
    }

    @Test
    void unaQueYaSalioNoSeCancela() {
        Workday enCurso = jornada(null, null).confirmada().iniciada(SALIDA, false);

        assertThatThrownBy(enCurso::cancelada)
                .isInstanceOf(InvalidWorkdayTransitionException.class)
                .hasMessage("La jornada está en curso y no puede pasar a cancelada.");
    }

    @Test
    void elTrazoEstaCompletoOFaltaEntero() {
        var ruta = new PlannedRoute("regreso", 1000, 600, SALIDA.plusHours(1));
        var tramo = new PlannedLeg("ida", SALIDA.plusMinutes(10));

        assertThat(jornada(ruta, tramo).route()).isEqualTo(ruta);
        assertThatThrownBy(() -> jornada(ruta, null)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> jornada(null, tramo)).isInstanceOf(IllegalArgumentException.class);
    }

    private static Workday jornada(@Nullable PlannedRoute ruta, @Nullable PlannedLeg tramo) {
        return Workday.nueva(
                UUID.randomUUID(),
                LocalDate.of(2027, 1, 4),
                UUID.randomUUID(),
                punto("Centro"),
                new PlannedHours(SALIDA, SALIDA.plusHours(8), 5, 0),
                ruta,
                List.of(WorkdayStop.nueva(punto("A"), tramo, List.of())));
    }

    private static Location punto(String nombre) {
        return Location.dePaquete(nombre, new BigDecimal("-0.2"), new BigDecimal("-78.5"), 100);
    }
}
