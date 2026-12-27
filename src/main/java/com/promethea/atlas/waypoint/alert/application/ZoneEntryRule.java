package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Condición {@code ZONE_ENTRY}: el vehículo está dentro de la zona de la regla, se mueva o no. Uno
 * que ya estaba dentro al activar la regla también abre; al salir, cierra.
 */
@Component
public class ZoneEntryRule implements CondicionDeRegla {

    private final ZonasDeReglas zonas;

    public ZoneEntryRule(ZonasDeReglas zonas) {
        this.zonas = zonas;
    }

    @Override
    public AlertType tipo() {
        return AlertType.ZONE_ENTRY;
    }

    @Override
    public Mono<Veredicto> evaluar(ReglaDeAlerta regla, PosicionEvaluada posicion) {
        UUID geocerca = regla.geofenceId();
        if (geocerca == null) {
            return Mono.empty();
        }
        return zonas.contiene(geocerca, posicion.punto())
                .map(dentro -> dentro ? Veredicto.ABRE : Veredicto.CIERRA);
    }
}
