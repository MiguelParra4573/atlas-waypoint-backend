package com.promethea.atlas.waypoint;

import com.promethea.atlas.waypoint.fleet.application.ZonasDeVehiculos;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.r2dbc.core.DatabaseClient;

/**
 * Deja la base vacía entre pruebas. Las clases de prueba comparten el mismo contenedor de Postgres
 * (el contexto de Spring se reutiliza), así que una clase que deje filas rompe a la siguiente por
 * las claves foráneas. {@code TRUNCATE ... CASCADE} evita tener que borrar en el orden correcto a
 * mano.
 *
 * <p>{@code work_schedule} queda vacío: sin fila general rigen los valores iniciales.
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
                     workday, workday_stop,
                     work_schedule, work_schedule_day,
                     driver, gps_device, gps_device_signal, vehicle, vehicle_type, app_user, alert_rule_config, holiday,
                     pico_placa_time_range, pico_placa_digit, pico_placa_excluded_type, place
            RESTART IDENTITY CASCADE
            """;

    /**
     * {@code alert_rule_config} apunta a {@code app_user}: el TRUNCATE la vacía y se resiembra
     * (012, 020 y 022).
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
              ('DELIVERY_DELAYED', true, true, 'MEDIUM', NULL, NULL, NULL, NULL),
              ('PICO_Y_PLACA', true, false, 'MEDIUM', NULL, NULL, NULL, NULL)
            """;

    /** Las franjas y los dígitos sembrados por 022; los tipos excluidos nacen vacíos. */
    private static final String RESEMBRAR_FRANJAS =
            """
            INSERT INTO pico_placa_time_range (start_time, end_time)
            VALUES ('06:00', '09:30'), ('16:00', '20:00')
            """;

    private static final String RESEMBRAR_DIGITOS =
            """
            INSERT INTO pico_placa_digit (day_of_week, digit)
            VALUES (1, 1), (1, 2), (2, 3), (2, 4), (3, 5), (3, 6), (4, 7), (4, 8), (5, 9), (5, 0)
            """;

    /** {@code holiday} también apunta a {@code app_user}; se resiembra como en 021. */
    private static final String RESEMBRAR_FERIADOS =
            """
            INSERT INTO holiday (date, name, kind) VALUES
              ('2027-01-01', 'Año Nuevo', 'FERIADO'),
              ('2027-02-08', 'Carnaval', 'FERIADO'),
              ('2027-02-09', 'Carnaval', 'FERIADO'),
              ('2027-03-26', 'Viernes Santo', 'FERIADO'),
              ('2027-04-30', 'Día del Trabajo (trasladado)', 'FERIADO'),
              ('2027-05-24', 'Batalla de Pichincha', 'FERIADO'),
              ('2027-08-09', 'Primer Grito de Independencia (trasladado)', 'FERIADO'),
              ('2027-10-08', 'Independencia de Guayaquil (trasladado)', 'FERIADO'),
              ('2027-11-01', 'Independencia de Cuenca (trasladado)', 'FERIADO'),
              ('2027-11-02', 'Día de los Difuntos', 'FERIADO'),
              ('2027-12-25', 'Navidad', 'FERIADO')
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
    private final ObjectProvider<ZonasDeVehiculos> zonas;

    DatabaseCleaner(DatabaseClient client, ObjectProvider<ZonasDeVehiculos> zonas) {
        this.client = client;
        this.zonas = zonas;
    }

    public void limpiar() {
        client.sql(TRUNCATE).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_REGLAS).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_TIPOS).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_FERIADOS).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_FRANJAS).fetch().rowsUpdated().block();
        client.sql(RESEMBRAR_DIGITOS).fetch().rowsUpdated().block();
        client.sql("DELETE FROM role_permission WHERE role_code NOT IN " + SEMBRADOS)
                .fetch()
                .rowsUpdated()
                .block();
        client.sql("DELETE FROM role WHERE code NOT IN " + SEMBRADOS).fetch().rowsUpdated().block();
        // Las pruebas insertan geocercas por SQL: sin esto verían las de la prueba anterior.
        zonas.ifAvailable(ZonasDeVehiculos::invalidar);
    }
}
