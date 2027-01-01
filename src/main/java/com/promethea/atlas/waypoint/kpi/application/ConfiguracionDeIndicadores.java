package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.PanelDeIndicadores;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/** Caso de uso: ver y cambiar qué indicadores muestra la torre. Vale para todos los usuarios. */
@Service
public class ConfiguracionDeIndicadores {

    private final PanelDeIndicadoresStore store;

    public ConfiguracionDeIndicadores(PanelDeIndicadoresStore store) {
        this.store = store;
    }

    public Mono<PanelDeIndicadores> actual() {
        return store.leer();
    }

    public Mono<PanelDeIndicadores> guardar(PanelDeIndicadores panel) {
        return store.guardar(panel).thenReturn(panel);
    }
}
