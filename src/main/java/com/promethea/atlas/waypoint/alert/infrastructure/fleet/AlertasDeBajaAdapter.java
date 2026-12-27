package com.promethea.atlas.waypoint.alert.infrastructure.fleet;

import com.promethea.atlas.waypoint.alert.application.AlertService;
import com.promethea.atlas.waypoint.fleet.application.AlertasDeBaja;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/** Adaptador de {@link AlertasDeBaja}: fleet avisa la baja y alert cierra lo suyo. */
@Component
public class AlertasDeBajaAdapter implements AlertasDeBaja {

    private final AlertService alertas;

    public AlertasDeBajaAdapter(AlertService alertas) {
        this.alertas = alertas;
    }

    @Override
    public Mono<Void> cerrar(UUID vehicleId) {
        return alertas.resolverPorBaja(vehicleId);
    }
}
