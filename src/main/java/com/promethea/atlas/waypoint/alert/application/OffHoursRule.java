package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Objects;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Condición {@code OFF_HOURS}: el vehículo se mueve a 5 km/h o más dentro de la franja de la regla.
 * El umbral evita contar el salto del GPS de un vehículo detenido. Cierra tras 10 minutos sin
 * llegar a esa velocidad; el fin de la franja lo cierra el barrido. Sin velocidad no se decide.
 */
@Component
public class OffHoursRule implements CondicionDeRegla {

    static final double VELOCIDAD_MINIMA_KMH = 5;

    /** Cuánto sin moverse cierra la alerta; la marca en Redis tiene que durar más que esto. */
    public static final Duration QUIETO_PARA_CERRAR = Duration.ofMinutes(10);

    private final EstadoDeMovimiento estado;
    private final Clock reloj;

    public OffHoursRule(EstadoDeMovimiento estado, Clock reloj) {
        this.estado = estado;
        this.reloj = reloj;
    }

    @Override
    public AlertType tipo() {
        return AlertType.OFF_HOURS;
    }

    @Override
    public Mono<Veredicto> evaluar(ReglaDeAlerta regla, PosicionEvaluada posicion) {
        Double velocidad = posicion.speedKmh();
        if (velocidad == null) {
            return Mono.empty();
        }
        UUID id = Objects.requireNonNull(regla.id());
        Instant momento = posicion.ts().toInstant();
        if (velocidad >= VELOCIDAD_MINIMA_KMH) {
            return estado.movimiento(posicion.vehicleId(), id, momento).thenReturn(Veredicto.ABRE);
        }
        // Una posición atrasada no cierra: tampoco marca desde cuándo está quieto.
        if (PicoYPlacaRule.atrasada(posicion, reloj.instant())) {
            return Mono.empty();
        }
        return estado.quietoDesde(posicion.vehicleId(), id, momento)
                .filter(desde -> !quietoPocoTiempo(desde, momento))
                .map(desde -> Veredicto.CIERRA);
    }

    static boolean quietoPocoTiempo(Instant desde, Instant hasta) {
        return Duration.between(desde, hasta).compareTo(QUIETO_PARA_CERRAR) < 0;
    }
}
