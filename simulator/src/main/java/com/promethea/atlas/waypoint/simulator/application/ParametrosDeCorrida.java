package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.ConfiguracionDeRuido;
import java.time.Duration;

/**
 * Lo que recibe una corrida (etapa 1). Los intervalos son parámetros para que las pruebas corran en
 * milisegundos; en una corrida de verdad son 2 y 5 segundos.
 *
 * @param vehiculos cuántos vehículos simular, N
 * @param semilla la del generador de ruido: misma semilla, mismo ruido
 */
public record ParametrosDeCorrida(
        int vehiculos,
        long semilla,
        Duration duracion,
        Duration intervaloMinimo,
        Duration intervaloMaximo,
        ConfiguracionDeRuido ruido) {}
