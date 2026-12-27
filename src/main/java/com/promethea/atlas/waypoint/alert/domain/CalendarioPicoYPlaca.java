package com.promethea.atlas.waypoint.alert.domain;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collections;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalInt;
import java.util.Set;
import java.util.TreeSet;

/**
 * El calendario del pico y placa: qué dígitos de placa tienen restricción cada día de la semana y
 * en qué franjas. La regla de alerta, el barrido y la consulta previa preguntan aquí, para no
 * contradecirse. Fecha y hora son las de Ecuador, y si el día está libre (feriado o suspensión) lo
 * dice quien pregunta.
 *
 * @param franjas de 1 a {@value #FRANJAS_MAXIMAS}, sin solaparse; quedan ordenadas por inicio
 * @param digitosPorDia solo los días con restricción
 */
public record CalendarioPicoYPlaca(
        List<FranjaHoraria> franjas, Map<DayOfWeek, Set<Integer>> digitosPorDia) {

    public static final int FRANJAS_MAXIMAS = 6;

    public CalendarioPicoYPlaca {
        franjas = franjas.stream().sorted(Comparator.comparing(FranjaHoraria::inicio)).toList();
        validar(franjas);
        var dias = new EnumMap<DayOfWeek, Set<Integer>>(DayOfWeek.class);
        digitosPorDia.forEach(
                (dia, digitos) -> {
                    if (digitos.stream().anyMatch(d -> d < 0 || d > 9)) {
                        throw new PicoYPlacaInvalidaException(
                                "digitsByDay", "Los dígitos van de 0 a 9");
                    }
                    if (!digitos.isEmpty()) {
                        dias.put(dia, Collections.unmodifiableSet(new TreeSet<>(digitos)));
                    }
                });
        digitosPorDia = Collections.unmodifiableMap(dias);
    }

    /** Los dígitos con restricción ese día; vacío si es libre o no tiene ninguno. */
    public Set<Integer> digitosDe(LocalDate fecha, boolean diaLibre) {
        return diaLibre ? Set.of() : digitosPorDia.getOrDefault(fecha.getDayOfWeek(), Set.of());
    }

    /** Si ese día hay restricción y la hora cae en una franja. */
    public boolean rige(LocalDate fecha, LocalTime hora, boolean diaLibre) {
        return !digitosDe(fecha, diaLibre).isEmpty()
                && franjas.stream().anyMatch(franja -> franja.contiene(hora));
    }

    /** Si el último dígito de la placa está entre los de ese día. */
    public boolean restringe(String placa, LocalDate fecha, boolean diaLibre) {
        OptionalInt digito = ultimoDigito(placa);
        return digito.isPresent() && digitosDe(fecha, diaLibre).contains(digito.getAsInt());
    }

    /** El último dígito que aparece en la placa, aunque la sigan letras. */
    static OptionalInt ultimoDigito(String placa) {
        for (int i = placa.length() - 1; i >= 0; i--) {
            char c = placa.charAt(i);
            if (c >= '0' && c <= '9') {
                return OptionalInt.of(c - '0');
            }
        }
        return OptionalInt.empty();
    }

    private static void validar(List<FranjaHoraria> ordenadas) {
        if (ordenadas.isEmpty() || ordenadas.size() > FRANJAS_MAXIMAS) {
            throw new PicoYPlacaInvalidaException(
                    "timeRanges", "Debe haber entre 1 y " + FRANJAS_MAXIMAS + " franjas");
        }
        for (int i = 1; i < ordenadas.size(); i++) {
            if (ordenadas.get(i - 1).seSolapaCon(ordenadas.get(i))) {
                throw new PicoYPlacaInvalidaException(
                        "timeRanges", "Las franjas no pueden solaparse");
            }
        }
    }
}
