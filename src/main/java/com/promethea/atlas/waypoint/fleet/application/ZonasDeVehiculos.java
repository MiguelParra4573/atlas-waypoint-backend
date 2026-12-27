package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Caso de uso de fleet para P14: dónde está un punto respecto de las geocercas de un vehículo.
 * Reusa {@code Polygon.contiene}, el ray casting de P03. Lo usa el adaptador de alert.
 */
@Service
public class ZonasDeVehiculos {

    private final GeocercasVigentesStore geocercas;
    private final PolygonFormat formato;

    public ZonasDeVehiculos(GeocercasVigentesStore geocercas, PolygonFormat formato) {
        this.geocercas = geocercas;
        this.formato = formato;
    }

    /**
     * Sin geocercas vigentes: {@code (false, false, null, null)}. Con ellas, dentro si alguna
     * contiene el punto, con el límite y el nombre de la primera que lo contiene. Fuera de todas,
     * el nombre solo va si hay una única: con varias no se sabe de cuál salió.
     *
     * <p>Sin decidir R6 de P14: el motor no debe consultar Postgres por mensaje; estas geocercas
     * irán a una caché en Redis que P03 invalida al escribir. Hasta entonces cada llamada consulta
     * la base.
     */
    public Mono<SituacionEnZonas> situacion(UUID vehicleId, double lat, double lon) {
        return geocercas
                .vigentesPara(vehicleId)
                .collectList()
                .map(vigentes -> situacionEn(vigentes, new Vertex(lat, lon)));
    }

    private SituacionEnZonas situacionEn(List<Geofence> vigentes, Vertex punto) {
        if (vigentes.isEmpty()) {
            return new SituacionEnZonas(false, false, null, null);
        }
        String unica = vigentes.size() == 1 ? vigentes.get(0).name() : null;
        return vigentes.stream()
                .filter(geocerca -> formato.leer(geocerca.polygon()).contiene(punto))
                .findFirst()
                .map(
                        geocerca ->
                                new SituacionEnZonas(
                                        true, true, geocerca.speedLimitKmh(), geocerca.name()))
                .orElseGet(() -> new SituacionEnZonas(true, false, null, unica));
    }
}
