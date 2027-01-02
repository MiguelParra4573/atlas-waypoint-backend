package com.promethea.atlas.waypoint.kpi.application;

import com.promethea.atlas.waypoint.kpi.domain.DistanciaRecorrida;
import com.promethea.atlas.waypoint.kpi.domain.MuestraDePosicion;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.stereotype.Service;

/**
 * La puerta de otros módulos a la cuenta del KPI 2, con su mismo filtro de saltos de GPS: dos
 * pantallas no pueden dar kilómetros distintos para las mismas lecturas.
 */
@Service
public class KilometrosRecorridos {

    private final KpisProperties propiedades;

    public KilometrosRecorridos(KpisProperties propiedades) {
        this.propiedades = propiedades;
    }

    public record Lectura(OffsetDateTime ts, double lat, double lon) {}

    public double deUnVehiculo(UUID vehicleId, List<Lectura> lecturas) {
        return DistanciaRecorrida.km(
                lecturas.stream()
                        .map(l -> new MuestraDePosicion(vehicleId, l.ts(), l.lat(), l.lon(), null))
                        .toList(),
                propiedades.velocidadMaximaKmh());
    }
}
