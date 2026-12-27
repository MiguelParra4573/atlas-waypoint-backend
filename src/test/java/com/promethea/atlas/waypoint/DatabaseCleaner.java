package com.promethea.atlas.waypoint;

import org.springframework.r2dbc.core.DatabaseClient;

/**
 * Deja la base vacía entre pruebas. Las clases de prueba comparten el mismo contenedor de Postgres
 * (el contexto de Spring se reutiliza), así que una clase que deje filas rompe a la siguiente por
 * las claves foráneas. {@code TRUNCATE ... CASCADE} evita tener que borrar en el orden correcto a
 * mano.
 *
 * <p>{@code role} y {@code role_permission} no se vacían, porque los siembra Liquibase una sola
 * vez: solo se borran los roles que haya creado una prueba. Una prueba nunca debe dejar cambiado un
 * rol sembrado.
 */
public class DatabaseCleaner {

    private static final String TRUNCATE =
            """
            TRUNCATE audit_log, outbox, alert, position, delivery, driver_assignment, vehicle_geofence,
                     route_point, route, geofence, location, distribution_center, delivery_window_template,
                     driver, gps_device, vehicle, vehicle_type, app_user, alert_rule_config
            RESTART IDENTITY CASCADE
            """;

    /**
     * {@code alert_rule_config} apunta a {@code app_user}: el TRUNCATE la vacía y se resiembra (012
     * y 020).
     */
    private static final String RESEMBRAR_REGLAS =
            """
            INSERT INTO alert_rule_config
              (type, de_fabrica, enabled, severity, lecturas_de_exceso, parada_minima_s,
               limite_global_kmh, sin_senal_s)
            VALUES
              ('SPEEDING', true, true, 'MEDIUM', 3, NULL, 90, NULL),
              ('GEOFENCE_EXIT', true, true, 'MEDIUM', NULL, NULL, NULL, NULL),
              ('LONG_STOP', true, true, 'MEDIUM', NULL, 120, NULL, NULL),
              ('NO_SIGNAL', true, true, 'MEDIUM', NULL, NULL, NULL, 60),
              ('DELIVERY_DELAYED', true, true, 'MEDIUM', NULL, NULL, NULL, NULL)
            """;

    /** {@code vehicle_type} se vacía con {@code vehicle} (FK) y se resiembra como en 014. */
    private static final String RESEMBRAR_TIPOS =
            """
            INSERT INTO vehicle_type (code, name) VALUES
              ('VAN', 'Furgoneta'), ('TRUCK', 'Camión'),
              ('MOTORCYCLE', 'Motocicleta'), ('CAR', 'Automóvil')
            """;

    private static final String SEMBRADOS = "('ADMIN', 'DESPACHADOR', 'SUPERVISOR')";

    private final DatabaseClient client;

    DatabaseCleaner(DatabaseClient client) {
        this.client = client;
    }

    public void limpiar() {
        client.sql(TRUNCATE).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_REGLAS).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_TIPOS).fetch().rowsUpdated().block();
        client.sql("DELETE FROM role_permission WHERE role_code NOT IN " + SEMBRADOS)
                .fetch()
                .rowsUpdated()
                .block();
        client.sql("DELETE FROM role WHERE code NOT IN " + SEMBRADOS).fetch().rowsUpdated().block();
    }
}
