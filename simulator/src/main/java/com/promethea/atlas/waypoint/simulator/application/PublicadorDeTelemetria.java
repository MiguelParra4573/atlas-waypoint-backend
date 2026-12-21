package com.promethea.atlas.waypoint.simulator.application;

import com.promethea.atlas.waypoint.simulator.domain.Lectura;

/** Puerto de salida: manda una lectura a la cola (etapa 5 de P08). Lo implementa Kafka. */
public interface PublicadorDeTelemetria {

    /**
     * Vuelve cuando la cola confirmó el mensaje, así el reporte cuenta solo lo que llegó. Si la
     * cola no responde, lanza la excepción tal cual.
     */
    void publicar(Lectura lectura);
}
