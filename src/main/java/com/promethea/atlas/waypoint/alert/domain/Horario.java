package com.promethea.atlas.waypoint.alert.domain;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.Collections;
import java.util.EnumSet;
import java.util.Set;

/**
 * Cuándo vigila una regla propia: unos días de la semana y una franja, en hora de Ecuador. Incluye
 * la hora de inicio y excluye la de fin. Si el fin es anterior al inicio, la franja cruza la
 * medianoche y pertenece al día en que empieza: {@code MONDAY} de 22:00 a 05:00 llega hasta el
 * martes a las 05:00.
 */
public record Horario(Set<DayOfWeek> dias, LocalTime inicio, LocalTime fin) {

    public Horario {
        if (dias.isEmpty()) {
            throw new ReglaDeAlertaInvalidaException("horario.days", "Elige al menos un día.");
        }
        if (inicio.equals(fin)) {
            throw new ReglaDeAlertaInvalidaException(
                    "horario.end", "La hora de fin debe ser distinta de la de inicio.");
        }
        // EnumSet recorre de lunes a domingo, sea cual sea el orden en que llegaron.
        dias = Collections.unmodifiableSet(EnumSet.copyOf(dias));
    }

    /** Si ese instante cae dentro de la franja de alguno de los días. */
    public boolean incluye(OffsetDateTime momento) {
        ZonedDateTime local = momento.atZoneSameInstant(Feriado.ZONA);
        DayOfWeek dia = local.getDayOfWeek();
        LocalTime hora = local.toLocalTime();
        if (inicio.isBefore(fin)) {
            return dias.contains(dia) && !hora.isBefore(inicio) && hora.isBefore(fin);
        }
        // Cruza la medianoche: antes de la medianoche manda el día de hoy; después, el de ayer.
        return (!hora.isBefore(inicio) && dias.contains(dia))
                || (hora.isBefore(fin) && dias.contains(dia.minus(1)));
    }
}
