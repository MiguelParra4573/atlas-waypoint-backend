package com.promethea.atlas.waypoint;

import com.promethea.atlas.waypoint.alert.domain.PuntoGeo;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.Objects;
import java.util.UUID;
import org.springframework.r2dbc.core.DatabaseClient;

/**
 * Un paquete ya asignado a un vehículo, con la jornada y la parada que lo contienen. Va por SQL
 * para que cualquier módulo compruebe que lo ignora, sin importar las clases de {@code delivery}.
 */
public final class PaquetesDePrueba {

    /** Dónde queda la parada: lejos de los puntos que usan las demás pruebas. */
    public static final PuntoGeo LUGAR = new PuntoGeo(-0.2, -78.5);

    private PaquetesDePrueba() {}

    /**
     * El paquete abre su ventana 8 horas antes de {@code finDeVentana}. El centro está a unos 11 km
     * de la parada, en {@code (-0.1, -78.5)}.
     */
    public static UUID guardar(
            DatabaseClient db,
            UUID vehiculo,
            LocalDate fecha,
            String estadoDeLaJornada,
            String estadoDelPaquete,
            String finDeVentana) {
        return Objects.requireNonNull(
                db.sql(
                                """
                                WITH centro AS (
                                  INSERT INTO distribution_center (name, lat, lon)
                                  VALUES ('Centro ' || gen_random_uuid(), -0.1, -78.5) RETURNING id),
                                origen AS (
                                  INSERT INTO location (name, lat, lon)
                                  VALUES ('Centro', -0.1, -78.5) RETURNING id),
                                destino AS (
                                  INSERT INTO location (name, lat, lon, reusable)
                                  VALUES ('Casa del cliente', -0.2, -78.5, false) RETURNING id),
                                jornada AS (
                                  INSERT INTO workday (vehicle_id, work_date, center_id,
                                    origin_location_id, status, departure_at, return_limit_at,
                                    service_minutes, departed_at)
                                  SELECT :vehiculo, :fecha, centro.id, origen.id, :jornada,
                                    CAST(:fin AS timestamptz) - interval '8 hours',
                                    CAST(:fin AS timestamptz), 5,
                                    CASE WHEN :jornada = 'IN_PROGRESS'
                                      THEN CAST(:fin AS timestamptz) - interval '8 hours' END
                                  FROM centro, origen RETURNING id),
                                parada AS (
                                  INSERT INTO workday_stop (workday_id, location_id, position)
                                  SELECT jornada.id, destino.id, 1 FROM jornada, destino
                                  RETURNING id, workday_id, location_id)
                                INSERT INTO delivery (vehicle_id, origin_location_id,
                                  destination_location_id, planned_start, planned_end, cargo_kg,
                                  status, workday_id, workday_stop_id, package_code, attempt,
                                  recipient)
                                SELECT :vehiculo, origen.id, parada.location_id,
                                  CAST(:fin AS timestamptz) - interval '8 hours',
                                  CAST(:fin AS timestamptz), 10, :paquete, parada.workday_id,
                                  parada.id, 'PKG-' || gen_random_uuid(), 1, 'Cliente'
                                FROM origen, parada RETURNING id
                                """)
                        .bind("vehiculo", vehiculo)
                        .bind("fecha", fecha)
                        .bind("jornada", estadoDeLaJornada)
                        .bind("paquete", estadoDelPaquete)
                        .bind("fin", OffsetDateTime.parse(finDeVentana))
                        .mapValue(UUID.class)
                        .one()
                        .block());
    }
}
