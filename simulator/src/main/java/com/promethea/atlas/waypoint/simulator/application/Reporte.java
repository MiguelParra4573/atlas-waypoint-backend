package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.TipoDeRuido;
import java.util.Map;

/**
 * El resumen de una corrida (etapa 6). Sus números se comparan con lo que persiste la ingesta, P09.
 *
 * @param publicados mensajes enviados a Kafka, duplicados incluidos
 * @param duplicados cuántos de ellos repetían un {@code (vehicleId, ts)} a propósito
 * @param desordenados cuántos salieron después de una lectura posterior
 * @param episodios cuántas veces empezó cada tipo de ruido
 */
public record Reporte(
        long publicados, long duplicados, long desordenados, Map<TipoDeRuido, Long> episodios) {}
