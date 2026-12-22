package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.Candidata;
import java.time.Clock;
import java.time.OffsetDateTime;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso del barrido de {@code NO_SIGNAL} (G-WPT-036): revisa la última posición de cada
 * vehículo operativo y, si pasó más del umbral, registra la alerta por la misma vía que las demás
 * reglas, así que la deduplicación es la de siempre. El cierre no es de este barrido: lo hace
 * {@link NoSignalRule} cuando vuelve a llegar una posición.
 */
@Service
@EnableConfigurationProperties(SinSenalProperties.class)
public class DeteccionDeSinSenal {

    private final UltimasSenales senales;
    private final DeteccionDeAlertas deteccion;
    private final SinSenalProperties propiedades;
    private final Clock reloj;

    public DeteccionDeSinSenal(
            UltimasSenales senales,
            DeteccionDeAlertas deteccion,
            SinSenalProperties propiedades,
            Clock reloj) {
        this.senales = senales;
        this.deteccion = deteccion;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    /** Una pasada: vacío cuando terminó de registrar a todos los vehículos callados. */
    public Mono<Void> barrer() {
        OffsetDateTime limite = OffsetDateTime.now(reloj).minus(propiedades.umbral());
        return senales.deVehiculosOperativos()
                .filter(senal -> senal.ts().isBefore(limite))
                .concatMap(
                        senal ->
                                deteccion.registrar(
                                        Candidata.de(senal.vehicleId(), AlertType.NO_SIGNAL)))
                .then();
    }
}
