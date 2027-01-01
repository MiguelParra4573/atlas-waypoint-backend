package com.promethea.atlas.waypoint.telemetry.application;

import com.promethea.atlas.waypoint.alert.application.LimiteEnPunto;
import com.promethea.atlas.waypoint.alert.application.LimiteVigente;
import java.math.BigDecimal;
import java.util.UUID;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * El límite de velocidad que acompaña a una posición en el mapa y en el detalle. Es un dato de
 * apoyo: si no se puede calcular va sin límite, y la posición sale igual.
 */
@Component
public class LimitesDePosiciones {

    private static final Logger log = LoggerFactory.getLogger(LimitesDePosiciones.class);
    private static final LimiteEnPunto SIN_LIMITE = new LimiteEnPunto(null, null, false);

    private final LimiteVigente limites;

    public LimitesDePosiciones(LimiteVigente limites) {
        this.limites = limites;
    }

    /** Siempre un valor y nunca un error. */
    public Mono<LimiteEnPunto> de(UUID vehicleId, BigDecimal lat, BigDecimal lon) {
        return Mono.defer(() -> limites.en(vehicleId, lat.doubleValue(), lon.doubleValue()))
                .onErrorResume(
                        error -> {
                            log.warn("Sin límite de velocidad para {}", vehicleId, error);
                            return Mono.empty();
                        })
                .defaultIfEmpty(SIN_LIMITE);
    }
}
