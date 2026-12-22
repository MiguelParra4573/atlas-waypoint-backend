package com.promethea.atlas.waypoint.delivery.infrastructure.scheduling;

import com.promethea.atlas.waypoint.delivery.application.CicloDeEntregaService;
import com.promethea.atlas.waypoint.delivery.application.EntregasProperties;
import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;
import reactor.core.Disposable;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/**
 * Barrido programado de P13 (G-WPT-024): cada periodo llama a {@link
 * CicloDeEntregaService#marcarVencidas}, la única fuente de DELAYED. Un fallo de una pasada se
 * anota y el barrido sigue con la siguiente.
 */
@Component
@EnableConfigurationProperties(EntregasProperties.class)
public class BarridoDeVencidas {

    private static final Logger log = LoggerFactory.getLogger(BarridoDeVencidas.class);

    private final CicloDeEntregaService ciclo;
    private final EntregasProperties propiedades;
    private Disposable suscripcion = () -> {};

    public BarridoDeVencidas(CicloDeEntregaService ciclo, EntregasProperties propiedades) {
        this.ciclo = ciclo;
        this.propiedades = propiedades;
    }

    @PostConstruct
    void iniciar() {
        if (propiedades.barridoActivo()) {
            suscripcion = flujo().subscribe();
        }
    }

    @PreDestroy
    void detener() {
        suscripcion.dispose();
    }

    /** El barrido como flujo, para probarlo con tiempo virtual. */
    Flux<Long> flujo() {
        return Flux.interval(propiedades.barridoVencidas())
                .concatMap(
                        tic ->
                                ciclo.marcarVencidas()
                                        .then()
                                        .onErrorResume(
                                                error -> {
                                                    log.warn("El barrido de vencidas falló", error);
                                                    return Mono.empty();
                                                })
                                        .thenReturn(tic));
    }
}
