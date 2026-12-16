package com.promethea.atlas.waypoint.simulator.infrastructure.arranque;

import com.promethea.atlas.waypoint.simulator.application.ParametrosDeCorrida;
import com.promethea.atlas.waypoint.simulator.domain.ConfiguracionDeRuido;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Las propiedades {@code simulador.*}. Se cambian al arrancar, por ejemplo {@code
 * --simulador.vehiculos=200 --simulador.semilla=7}.
 *
 * @param correrAlArrancar en false, el runner no hace nada: lo usan las pruebas que levantan Spring
 * @param particiones cuántas debe tener el topic; son las que crea {@code platform/kafka}
 */
@ConfigurationProperties("simulador")
public record SimuladorProperties(
        boolean correrAlArrancar,
        int vehiculos,
        long semilla,
        Duration duracion,
        Duration intervaloMinimo,
        Duration intervaloMaximo,
        String topic,
        int particiones,
        ConfiguracionDeRuido ruido) {

    public ParametrosDeCorrida aParametros() {
        return new ParametrosDeCorrida(
                vehiculos, semilla, duracion, intervaloMinimo, intervaloMaximo, ruido);
    }
}
