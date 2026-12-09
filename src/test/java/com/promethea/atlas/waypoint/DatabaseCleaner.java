package com.promethea.atlas.waypoint;

import org.springframework.r2dbc.core.DatabaseClient;

/**
 * Deja la base vacía entre pruebas. Las clases de prueba comparten el mismo contenedor de Postgres
 * (el contexto de Spring se reutiliza), así que una clase que deje filas rompe a la siguiente por
 * las claves foráneas. {@code TRUNCATE ... CASCADE} evita tener que borrar en el orden correcto a
 * mano.
 */
public class DatabaseCleaner {

    private static final String TRUNCATE =
            """
            TRUNCATE alert, position, delivery, driver_assignment, vehicle_geofence,
                     route_point, route, geofence, location, driver, vehicle, app_user
            RESTART IDENTITY CASCADE
            """;

    private final DatabaseClient client;

    DatabaseCleaner(DatabaseClient client) {
        this.client = client;
    }

    public void limpiar() {
        client.sql(TRUNCATE).fetch().rowsUpdated().block();
    }
}
