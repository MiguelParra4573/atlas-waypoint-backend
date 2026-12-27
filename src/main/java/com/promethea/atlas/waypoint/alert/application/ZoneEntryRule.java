package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.Alert;
import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.MotivoDeAlerta;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.time.Instant;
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
    private final ZonaDeRestriccion geocercas;

    public ZoneEntryRule(ZonasDeReglas zonas, ZonaDeRestriccion geocercas) {
        this.zonas = zonas;
        this.geocercas = geocercas;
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

    @Override
    public Mono<MotivoDeAlerta> motivo(ReglaDeAlerta regla, PosicionEvaluada posicion) {
        MotivoDeAlerta aqui = MotivoDeAlerta.en(posicion.punto());
        return Mono.justOrEmpty(regla.geofenceId())
                .flatMap(zonas::nombre)
                .map(aqui::conZona)
                .defaultIfEmpty(aqui);
    }

    /** Sin posición nueva solo cambia si desactivan la geocerca, como en el pico y placa. */
    @Override
    public Mono<Boolean> sigueCumpliendose(ReglaDeAlerta regla, Alert alerta, Instant ahora) {
        UUID geocerca = regla.geofenceId();
        return geocerca == null ? Mono.just(false) : geocercas.activa(geocerca);
    }
}
