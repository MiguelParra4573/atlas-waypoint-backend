package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.ConfiguracionPicoYPlaca;
import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Si a un vehículo le toca pico y placa en un momento, sin mirar dónde está. La regla y el barrido
 * preguntan aquí, para que no se contradigan.
 *
 * <p>Va de lo barato a lo caro: día y franja se deciden en memoria y solo dentro de ellos se
 * consultan el calendario de feriados y el vehículo.
 */
@Service
public class RestriccionPicoYPlaca {

    private final CalendarioDeFeriados feriados;
    private final DatosDeVehiculos vehiculos;

    public RestriccionPicoYPlaca(CalendarioDeFeriados feriados, DatosDeVehiculos vehiculos) {
        this.feriados = feriados;
        this.vehiculos = vehiculos;
    }

    /**
     * Si el vehículo tiene restricción en ese momento.
     *
     * @param momento en la hora de Ecuador
     * @return false también si el vehículo no existe o está dado de baja. Un fallo de la base sale
     *     tal cual: sin dato no se decide
     */
    public Mono<Boolean> rige(
            ConfiguracionPicoYPlaca configuracion, UUID vehicleId, ZonedDateTime momento) {
        LocalDate fecha = momento.toLocalDate();
        if (!configuracion.calendario().rige(fecha, momento.toLocalTime(), false)) {
            return Mono.just(false);
        }
        return feriados.delDia(fecha)
                .hasElement()
                .flatMap(
                        libre ->
                                libre
                                        ? Mono.just(false)
                                        : vehiculos
                                                .vehiculo(vehicleId, fecha)
                                                .map(v -> leToca(configuracion, v, fecha))
                                                .defaultIfEmpty(false));
    }

    /** La parte del vehículo, para una fecha que ya se sabe que no es libre. */
    static boolean leToca(
            ConfiguracionPicoYPlaca configuracion, VehiculoVigilado vehiculo, LocalDate fecha) {
        return vehiculo.operativo()
                && !vehiculo.exento()
                && configuracion.restringe(vehiculo.placa(), vehiculo.tipo(), fecha, false);
    }
}
