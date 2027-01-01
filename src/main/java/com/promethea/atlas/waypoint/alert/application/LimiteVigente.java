package com.promethea.atlas.waypoint.alert.application;

import com.promethea.atlas.waypoint.alert.domain.AlertType;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.alert.domain.ReglaDeAlerta;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * El único cálculo del límite de velocidad: el de la geocerca donde está el vehículo combinado con
 * el de su regla {@code SPEEDING}. Lo usan {@link SpeedingRule} para alertar y telemetry para
 * mostrarlo, así que la pantalla y la alerta no se pueden contradecir.
 */
@Service
public class LimiteVigente {

    private final ReglasDeAlerta reglas;
    private final ZonasDelVehiculo zonas;

    public LimiteVigente(ReglasDeAlerta reglas, ZonasDelVehiculo zonas) {
        this.reglas = reglas;
        this.zonas = zonas;
    }

    /** El límite para ese vehículo en ese punto. Siempre un valor, con límite nulo si no hay. */
    public Mono<LimiteEnPunto> en(UUID vehicleId, double lat, double lon) {
        return reglas.vigente(AlertType.SPEEDING, vehicleId)
                .flatMap(regla -> segun(regla, vehicleId, new PuntoGeo(lat, lon)));
    }

    /** Lo mismo con la regla ya elegida. */
    Mono<LimiteEnPunto> segun(ReglaDeAlerta regla, UUID vehicleId, PuntoGeo punto) {
        return zonas.situacion(vehicleId, punto)
                .map(
                        situacion -> {
                            Integer deZona = situacion.limiteKmh();
                            Integer limite = regla.limiteDeVelocidad(deZona);
                            return new LimiteEnPunto(
                                    limite,
                                    // Fuera de todas, el nombre que venga no es donde está.
                                    situacion.dentro() ? situacion.zona() : null,
                                    deZona != null && deZona.equals(limite));
                        });
    }
}
