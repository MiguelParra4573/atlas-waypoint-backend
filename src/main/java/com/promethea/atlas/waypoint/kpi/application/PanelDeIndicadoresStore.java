package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.PanelDeIndicadores;
import reactor.core.publisher.Mono;

/** Puerto de salida: dónde se guarda la configuración de los indicadores. */
public interface PanelDeIndicadoresStore {

    Mono<PanelDeIndicadores> leer();

    /** Reemplaza todo de una vez: nunca queda a medias. */
    Mono<Void> guardar(PanelDeIndicadores panel);
}
