package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · FichasDeVehiculosAdapter
Qué es     Adaptador de FichasDeVehiculos: una consulta que junta vehicle, su entrega activa y su
           conductor actual.
Declara    `@Component public class FichasDeVehiculosAdapter implements FichasDeVehiculos`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 buscar.
Terminaste FichasDeVehiculosAdapterTests pasa entera. Al terminar, borra este comentario.
Igual a    FlotaConocidaAdapter, en este paquete: SQL directo con DatabaseClient.
*/
@Component
public class FichasDeVehiculosAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
    */

    /*
    2 · buscar
    Firma     @Override public Mono<FichaDeVehiculo> buscar(UUID vehicleId)
    Hace      1. Un SELECT de vehicle v con dos LEFT JOIN, para que falte una sin perder la fila:
                 - delivery d ON d.vehicle_id = v.id AND d.status IN ('PENDING', 'IN_TRANSIT',
                   'DELAYED'); son los estados activos de findActivasPorVehiculo.
                 - driver_assignment a ON a.vehicle_id = v.id AND a.ended_at IS NULL, y driver r
                   ON r.id = a.driver_id.
                 WHERE v.id = :id, ORDER BY d.planned_start y LIMIT 1, por si hay varias activas.
              2. .map de la fila: EntregaActual solo si d.id no es nulo, y ConductorActual solo si
                 r.id no es nulo. Arma la FichaDeVehiculo.
              3. .one(): vacío si el vehículo no existe.
    Pista     Con alias en el SELECT (d.id AS delivery_id) se lee fila.get("delivery_id",
              UUID.class), que devuelve null si el LEFT JOIN no encontró nada.
    Ojo       Con JOIN en vez de LEFT JOIN, un vehículo sin entrega desaparece y responde 404, cuando
              el criterio 6 pide 200 con los campos vacíos.
    */
}
