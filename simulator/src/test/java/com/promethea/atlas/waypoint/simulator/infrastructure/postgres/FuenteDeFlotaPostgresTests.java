package com.promethea.atlas.waypoint.simulator.infrastructure.postgres;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.simulator.application.VehiculoEnRuta;
import com.zaxxer.hikari.HikariDataSource;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * El adaptador contra un Postgres real. Las tablas son el subconjunto de las del backend que lee el
 * simulador: es el acoplamiento que G-WPT-033 declara. La conexión del adaptador va read-only, como
 * en application.properties.
 */
class FuenteDeFlotaPostgresTests {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16");

    private static JdbcClient admin;
    private static HikariDataSource soloLectura;
    private static FuenteDeFlotaPostgres fuente;

    @BeforeAll
    static void arrancar() {
        POSTGRES.start();
        admin =
                JdbcClient.create(
                        new DriverManagerDataSource(
                                POSTGRES.getJdbcUrl(),
                                POSTGRES.getUsername(),
                                POSTGRES.getPassword()));
        admin.sql(
                        """
                        CREATE TABLE vehicle (
                            id uuid PRIMARY KEY, plate varchar(20) NOT NULL UNIQUE,
                            status varchar(20) NOT NULL);
                        CREATE TABLE route (
                            id uuid PRIMARY KEY, name varchar(100) NOT NULL UNIQUE,
                            active boolean NOT NULL);
                        CREATE TABLE route_point (
                            id uuid PRIMARY KEY DEFAULT gen_random_uuid(),
                            route_id uuid NOT NULL REFERENCES route (id), seq int NOT NULL,
                            lat numeric(9,6) NOT NULL, lon numeric(9,6) NOT NULL);
                        CREATE TABLE route_traffic_light (
                            route_id uuid NOT NULL REFERENCES route (id),
                            distance_m numeric(8,1) NOT NULL);
                        """)
                .update();
        soloLectura = new HikariDataSource();
        soloLectura.setJdbcUrl(POSTGRES.getJdbcUrl());
        soloLectura.setUsername(POSTGRES.getUsername());
        soloLectura.setPassword(POSTGRES.getPassword());
        soloLectura.setReadOnly(true);
        soloLectura.addDataSourceProperty("readOnlyMode", "always");
        fuente = new FuenteDeFlotaPostgres(JdbcClient.create(soloLectura));
    }

    @AfterAll
    static void parar() {
        soloLectura.close();
        POSTGRES.stop();
    }

    @BeforeEach
    void vaciar() {
        admin.sql("TRUNCATE route_traffic_light, route_point, route, vehicle").update();
    }

    private static UUID vehiculo(String placa, String estado) {
        UUID id = UUID.randomUUID();
        admin.sql("INSERT INTO vehicle (id, plate, status) VALUES (?, ?, ?)")
                .params(id, placa, estado)
                .update();
        return id;
    }

    private static void ruta(String nombre, boolean activa, int puntos) {
        UUID id = UUID.randomUUID();
        admin.sql("INSERT INTO route (id, name, active) VALUES (?, ?, ?)")
                .params(id, nombre, activa)
                .update();
        for (int seq = puntos; seq >= 1; seq--) {
            admin.sql("INSERT INTO route_point (route_id, seq, lat, lon) VALUES (?, ?, ?, ?)")
                    .params(id, seq, 4.6 + seq / 1000.0, -74.07)
                    .update();
        }
    }

    @Test
    void soloLosOperativosEnOrdenDePlacaYHastaElTope() {
        UUID b = vehiculo("SIM-002", "ACTIVE");
        UUID a = vehiculo("SIM-001", "IDLE");
        vehiculo("SIM-003", "IDLE");
        vehiculo("SIM-000", "MAINTENANCE");
        vehiculo("SIM-004", "DECOMMISSIONED");
        ruta("Norte", true, 3);

        List<VehiculoEnRuta> flota = fuente.cargar(2);

        assertThat(flota).extracting(VehiculoEnRuta::vehicleId).containsExactly(a, b);
    }

    @Test
    void losPuntosVanEnOrdenDeSeq() {
        vehiculo("SIM-001", "IDLE");
        ruta("Norte", true, 3);

        var puntos = fuente.cargar(1).get(0).ruta().puntos();

        assertThat(puntos).extracting(punto -> punto.lat()).containsExactly(4.601, 4.602, 4.603);
    }

    @Test
    void cadaRutaTraeSusSemaforosEnOrden() {
        for (int i = 1; i <= 4; i++) {
            vehiculo("SIM-00" + i, "IDLE");
        }
        ruta("A", true, 2);
        ruta("B", true, 2);
        admin.sql(
                        "INSERT INTO route_traffic_light SELECT id, m FROM route,"
                                + " (VALUES (80.5), (20.0)) AS s (m) WHERE name = 'A'")
                .update();

        var flota = fuente.cargar(4);

        assertThat(flota.get(0).ruta().semaforos()).containsExactly(20.0, 80.5);
        assertThat(flota.get(3).ruta().semaforos()).isEmpty();
    }

    @Test
    void sinLaTablaDeSemaforosLaFlotaCargaIgual() {
        vehiculo("SIM-001", "IDLE");
        ruta("A", true, 2);
        admin.sql("ALTER TABLE route_traffic_light RENAME TO otra").update();
        try {
            assertThat(fuente.cargar(1).get(0).ruta().semaforos()).isEmpty();
        } finally {
            admin.sql("ALTER TABLE otra RENAME TO route_traffic_light").update();
        }
    }

    @Test
    void conMenosRutasQueVehiculosLasRutasSeRepiten() {
        vehiculo("SIM-001", "IDLE");
        vehiculo("SIM-002", "IDLE");
        vehiculo("SIM-003", "IDLE");
        vehiculo("SIM-004", "IDLE");
        ruta("A", true, 2);

        assertThat(fuente.cargar(4))
                .extracting(vehiculo -> vehiculo.ruta().nombre())
                .containsExactly("A", "A", "A", "A");
    }

    @Test
    void lasPlacasSeguidasCompartenRutaAunqueSePidanMenos() {
        for (int i = 1; i <= 7; i++) {
            vehiculo("SIM-00" + i, "IDLE");
        }
        ruta("A", true, 2);
        ruta("B", true, 2);

        assertThat(fuente.cargar(7))
                .extracting(vehiculo -> vehiculo.ruta().nombre())
                .containsExactly("A", "A", "A", "B", "B", "B", "A");
        assertThat(fuente.cargar(4))
                .extracting(vehiculo -> vehiculo.ruta().nombre())
                .containsExactly("A", "A", "A", "B");
    }

    @Test
    void retirarUnVehiculoNoCambiaLaRutaDeLosDemas() {
        for (int i = 1; i <= 7; i++) {
            vehiculo("SIM-00" + i, "IDLE");
        }
        ruta("A", true, 2);
        ruta("B", true, 2);
        admin.sql("UPDATE vehicle SET status = 'MAINTENANCE' WHERE plate = 'SIM-001'").update();
        admin.sql("UPDATE vehicle SET status = 'DECOMMISSIONED' WHERE plate = 'SIM-004'").update();

        assertThat(fuente.cargar(7))
                .extracting(vehiculo -> vehiculo.ruta().nombre())
                .containsExactly("A", "A", "B", "B", "A");
    }

    @Test
    void sinRutasUtilesLaFlotaVieneVacia() {
        vehiculo("SIM-001", "IDLE");
        ruta("Inactiva", false, 3);
        ruta("UnPunto", true, 1);

        assertThat(fuente.cargar(10)).isEmpty();
    }

    @Test
    void laConexionDelAdaptadorNoPuedeEscribir() {
        JdbcClient lectura = JdbcClient.create(soloLectura);

        assertThatThrownBy(
                        () ->
                                lectura.sql(
                                                "INSERT INTO vehicle (id, plate, status) VALUES"
                                                        + " (gen_random_uuid(), 'X', 'IDLE')")
                                        .update())
                .hasMessageContaining("read-only");
    }
}
