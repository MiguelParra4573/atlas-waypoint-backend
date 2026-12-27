package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import com.promethea.atlas.waypoint.alert.domain.Feriado;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZonedDateTime;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Regla {@code PICO_Y_PLACA}: el vehículo circula (1 km/h o más) dentro de la zona en un momento en
 * que le toca restricción. Decide con la hora de la posición, en Ecuador.
 *
 * <p>A diferencia de las demás reglas, un fallo de la base no sale: se registra y no se decide
 * nada, para no tumbar la ingesta ni cerrar alertas a ciegas.
 */
@Component
public class PicoYPlacaRule implements AlertRule {

    private static final Logger LOG = LoggerFactory.getLogger(PicoYPlacaRule.class);

    /** Más vieja que esto, una posición ya no dice dónde está el vehículo. */
    static final Duration ATRASO_TOLERADO = Duration.ofMinutes(2);

    private final ConfiguracionDePicoYPlaca configuracion;
    private final RestriccionPicoYPlaca restriccion;
    private final ZonaDeRestriccion zona;
    private final Clock reloj;

    public PicoYPlacaRule(
            ConfiguracionDePicoYPlaca configuracion,
            RestriccionPicoYPlaca restriccion,
            ZonaDeRestriccion zona,
            Clock reloj) {
        this.configuracion = configuracion;
        this.restriccion = restriccion;
        this.zona = zona;
        this.reloj = reloj;
    }

    @Override
    public AlertType tipo() {
        return AlertType.PICO_Y_PLACA;
    }

    @Override
    public Mono<Candidata> evaluar(PosicionEvaluada posicion) {
        if (posicion.speedKmh() == null || posicion.detenido()) {
            return Mono.empty();
        }
        return configuracion
                .vigente()
                .filter(c -> c.enabled())
                .flatMap(
                        c -> {
                            UUID geocerca = c.geofenceId();
                            if (geocerca == null) {
                                return Mono.empty();
                            }
                            return restriccion
                                    .rige(c, posicion.vehicleId(), momentoDe(posicion))
                                    .filter(rige -> rige)
                                    .flatMap(
                                            rige ->
                                                    zona.zonaQueContiene(
                                                            geocerca, posicion.punto()))
                                    .map(nombre -> candidata(posicion, nombre));
                        })
                .onErrorResume(
                        error -> {
                            sinDato(error);
                            return Mono.empty();
                        });
    }

    private Candidata candidata(PosicionEvaluada posicion, String zonaActual) {
        return Candidata.de(posicion.vehicleId(), tipo())
                .conMotivo(MotivoDeAlerta.en(posicion.punto()).conZona(zonaActual));
    }

    /**
     * Cesa al salir de la zona, al terminar la franja o cuando la restricción deja de aplicarle
     * (feriado, exención, tipo excluido, dígito, baja, zona cambiada o desactivada). Detenerse no
     * la cierra. Apagar la regla tampoco: las abiertas siguen su ciclo. Sin zona elegida no se
     * decide.
     *
     * <p>Una posición atrasada (un celular que descarga su cola) cuenta dónde estaba el vehículo,
     * no dónde está: no cierra la alerta vigente. El fin de la franja lo cubre el barrido.
     */
    @Override
    public Mono<Boolean> cesa(PosicionEvaluada posicion) {
        if (atrasada(posicion, reloj.instant())) {
            return Mono.just(false);
        }
        return configuracion
                .vigente()
                .flatMap(
                        c -> {
                            UUID geocerca = c.geofenceId();
                            if (geocerca == null) {
                                return Mono.just(false);
                            }
                            return restriccion
                                    .rige(c, posicion.vehicleId(), momentoDe(posicion))
                                    .flatMap(
                                            rige ->
                                                    rige
                                                            ? zona.zonaQueContiene(
                                                                            geocerca,
                                                                            posicion.punto())
                                                                    .hasElement()
                                                                    .map(dentro -> !dentro)
                                                            : Mono.just(true));
                        })
                .defaultIfEmpty(false)
                .onErrorResume(
                        error -> {
                            sinDato(error);
                            return Mono.just(false);
                        });
    }

    /** Si la posición es tan vieja que no puede cerrar ninguna alerta. */
    static boolean atrasada(PosicionEvaluada posicion, Instant ahora) {
        return posicion.ts().toInstant().isBefore(ahora.minus(ATRASO_TOLERADO));
    }

    private static ZonedDateTime momentoDe(PosicionEvaluada posicion) {
        return posicion.ts().atZoneSameInstant(Feriado.ZONA);
    }

    private static void sinDato(Throwable error) {
        LOG.warn("No se pudo evaluar el pico y placa", error);
    }
}
