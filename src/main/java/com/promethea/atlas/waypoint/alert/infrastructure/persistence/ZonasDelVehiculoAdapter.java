package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import com.promethea.atlas.waypoint.alert.application.SituacionEnZona;
import com.promethea.atlas.waypoint.alert.application.ZonasDelVehiculo;
import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import com.promethea.atlas.waypoint.fleet.application.ZonasDeVehiculos;
import java.util.UUID;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Mono;

/**
 * Adaptador de {@link ZonasDelVehiculo}: traduce entre alert y fleet. Un módulo entra a otro solo
 * por su paquete {@code application}, así que llama a {@link ZonasDeVehiculos} y convierte el
 * record, para que alert no importe nada de fleet.
 */
@Component
public class ZonasDelVehiculoAdapter implements ZonasDelVehiculo {

    private final ZonasDeVehiculos zonas;

    public ZonasDelVehiculoAdapter(ZonasDeVehiculos zonas) {
        this.zonas = zonas;
    }

    @Override
    public Mono<SituacionEnZona> situacion(UUID vehicleId, PuntoGeo punto) {
        return zonas.situacion(vehicleId, punto.lat(), punto.lon())
                .map(s -> new SituacionEnZona(s.tieneZonas(), s.dentro(), s.limiteKmh(), s.zona()));
    }
}
