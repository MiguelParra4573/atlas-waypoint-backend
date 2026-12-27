package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.fleet.domain.Geofence;
import com.promethea.atlas.waypoint.fleet.domain.Polygon;
import com.promethea.atlas.waypoint.fleet.domain.Vertex;
import java.util.UUID;
import org.springframework.stereotype.Service;
import reactor.core.publisher.Mono;

/**
 * Si un punto está dentro de una geocerca concreta, asignada o no a algún vehículo. Una geocerca
 * desactivada o inexistente no cuenta como zona. Un fallo de la base sale tal cual.
 */
@Service
public class PuntoEnGeocerca {

    private final GeofenceStore geocercas;
    private final PolygonFormat formato;

    public PuntoEnGeocerca(GeofenceStore geocercas, PolygonFormat formato) {
        this.geocercas = geocercas;
        this.formato = formato;
    }

    /** Si la geocerca existe y está activa. */
    public Mono<Boolean> activa(UUID geofenceId) {
        return geocercas.buscarPorId(geofenceId).map(Geofence::active).defaultIfEmpty(false);
    }

    /** El nombre de la geocerca, solo si está activa y su polígono contiene el punto. */
    public Mono<String> nombreSiContiene(UUID geofenceId, double lat, double lon) {
        return perimetro(geofenceId)
                .filter(perimetro -> perimetro.contiene(lat, lon))
                .map(Perimetro::nombre);
    }

    /** El perímetro de la geocerca; vacío si no existe o está desactivada. */
    public Mono<Perimetro> perimetro(UUID geofenceId) {
        return geocercas
                .buscarPorId(geofenceId)
                .filter(Geofence::active)
                .map(geocerca -> new Leido(geocerca.name(), formato.leer(geocerca.polygon())));
    }

    private record Leido(String nombre, Polygon poligono) implements Perimetro {

        @Override
        public boolean contiene(double lat, double lon) {
            return poligono.contiene(new Vertex(lat, lon));
        }
    }
}
