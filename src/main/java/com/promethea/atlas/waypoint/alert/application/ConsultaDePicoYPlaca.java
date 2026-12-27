package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.application.ResumenPicoYPlaca.Motivo;
import com.promethea.atlas.waypoint.alert.domain.ClaseDeFeriado;
import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.PicoYPlacaInvalidaException;
import java.time.Clock;
import java.time.DateTimeException;
import java.time.LocalDate;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * P22: qué vehículos tienen restricción un día, para avisar antes de que salgan. Decide con el
 * mismo calendario que la alerta. No mira la zona: la lista es de quién no puede circular por ella.
 */
@Service
public class ConsultaDePicoYPlaca {

    private final ConfiguracionDePicoYPlaca configuracion;
    private final CalendarioDeFeriados feriados;
    private final DatosDeVehiculos vehiculos;
    private final Clock reloj;

    public ConsultaDePicoYPlaca(
            ConfiguracionDePicoYPlaca configuracion,
            CalendarioDeFeriados feriados,
            DatosDeVehiculos vehiculos,
            Clock reloj) {
        this.configuracion = configuracion;
        this.feriados = feriados;
        this.vehiculos = vehiculos;
        this.reloj = reloj;
    }

    /**
     * El resumen de ese día.
     *
     * @param fecha {@code AAAA-MM-DD}; nula es hoy en Ecuador. {@code 422} si no es una fecha
     */
    public Mono<ResumenPicoYPlaca> del(@Nullable String fecha) {
        return Mono.defer(
                () -> {
                    LocalDate dia =
                            fecha == null
                                    ? LocalDate.ofInstant(reloj.instant(), Feriado.ZONA)
                                    : fechaDe(fecha);
                    return configuracion.vigente().flatMap(c -> resumen(c, dia));
                });
    }

    private Mono<ResumenPicoYPlaca> resumen(ConfiguracionPicoYPlaca c, LocalDate dia) {
        if (!c.enabled()) {
            return Mono.just(ResumenPicoYPlaca.sinRestriccion(dia, false, Motivo.DISABLED, null));
        }
        return feriados.delDia(dia)
                .map(
                        f ->
                                ResumenPicoYPlaca.sinRestriccion(
                                        dia,
                                        true,
                                        f.clase() == ClaseDeFeriado.SUSPENSION
                                                ? Motivo.SUSPENSION
                                                : Motivo.HOLIDAY,
                                        f.nombre()))
                .switchIfEmpty(Mono.defer(() -> delDiaCorriente(c, dia)));
    }

    private Mono<ResumenPicoYPlaca> delDiaCorriente(ConfiguracionPicoYPlaca c, LocalDate dia) {
        Set<Integer> digitos = c.calendario().digitosDe(dia, false);
        if (digitos.isEmpty()) {
            return Mono.just(
                    ResumenPicoYPlaca.sinRestriccion(dia, true, Motivo.WEEKEND_OR_FREE_DAY, null));
        }
        return vehiculos
                .operativos(dia)
                .filter(v -> RestriccionPicoYPlaca.leToca(c, v, dia))
                .collectList()
                .map(
                        lista ->
                                new ResumenPicoYPlaca(
                                        dia,
                                        true,
                                        null,
                                        null,
                                        digitos,
                                        c.calendario().franjas(),
                                        lista));
    }

    private static LocalDate fechaDe(String texto) {
        if (texto.matches("\\d{4}-\\d{2}-\\d{2}")) {
            try {
                return LocalDate.parse(texto);
            } catch (DateTimeException e) {
                throw fechaInvalida();
            }
        }
        throw fechaInvalida();
    }

    private static PicoYPlacaInvalidaException fechaInvalida() {
        return new PicoYPlacaInvalidaException("date", "La fecha debe ser AAAA-MM-DD y existir");
    }
}
