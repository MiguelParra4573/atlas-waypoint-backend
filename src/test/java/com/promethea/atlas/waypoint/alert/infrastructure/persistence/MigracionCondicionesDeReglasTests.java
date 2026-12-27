package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** La 024 sobre una base con alertas y reglas propias, sus restricciones y su rollback. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionCondicionesDeReglasTests {

    private static final String BASE = "migracion_024";

    private static final String ALERTAS =
            "SELECT concat_ws('|', type, severity, status) FROM alert ORDER BY type";

    private static final String REGLAS =
            "SELECT concat_ws('|', type, name, enabled, severity) FROM alert_rule_config ORDER BY"
                    + " type, name";

    private static final String ALERTA =
            "INSERT INTO alert (vehicle_id, type, severity) SELECT id, '%s', 'LOW' FROM vehicle";

    private static final String ALERTA_DE_REGLA =
            "INSERT INTO alert (vehicle_id, type, severity, rule_id, rule_name) SELECT id, '%s',"
                    + " 'LOW', '%s', 'Regla' FROM vehicle";

    private static final String FUERA_DE_HORARIO =
            "INSERT INTO alert_rule_config (id, type, name, de_fabrica, enabled, severity,"
                    + " horario_dias, horario_inicio, horario_fin) VALUES (gen_random_uuid(),"
                    + " 'OFF_HOURS', '%s', false, true, 'LOW', '{1,2}', '22:00', '05:00')";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void conservaLosDatosPermiteUnaAlertaPorReglaYSeDeshace() throws Exception {
        int previos = 0;
        int propios = 0;
        for (Resource archivo :
                new PathMatchingResourcePatternResolver()
                        .getResources("classpath:db/changelog/changes/*.yaml")) {
            String nombre = Objects.requireNonNull(archivo.getFilename());
            int cuantos =
                    archivo.getContentAsString(StandardCharsets.UTF_8)
                                    .split("- changeSet:", -1)
                                    .length
                            - 1;
            if (nombre.startsWith("024-")) {
                propios += cuantos;
            } else if (nombre.compareTo("024-") < 0) {
                previos += cuantos;
            }
        }
        cambiar(previos, propios);
    }

    private void cambiar(int previos, int propios) throws Exception {
        ejecutar(postgres.getJdbcUrl(), "DROP DATABASE IF EXISTS " + BASE);
        ejecutar(postgres.getJdbcUrl(), "CREATE DATABASE " + BASE);
        String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + BASE);

        try (Connection conexion = conectar(url);
                Liquibase liquibase =
                        new Liquibase(
                                "db/changelog/db.changelog-master.yaml",
                                new ClassLoaderResourceAccessor(),
                                DatabaseFactory.getInstance()
                                        .findCorrectDatabaseImplementation(
                                                new JdbcConnection(conexion)))) {
            liquibase.update(previos, "");
            ejecutar(url, "INSERT INTO vehicle (plate, type) VALUES ('PBA1231', 'VAN')");
            ejecutar(url, ALERTA.formatted("SPEEDING"));
            ejecutar(url, ALERTA.formatted("PICO_Y_PLACA"));
            ejecutar(
                    url,
                    "INSERT INTO alert_rule_config (id, type, name, de_fabrica, enabled, severity,"
                            + " parada_minima_s) VALUES ('00000000-0000-0000-0000-000000000001',"
                            + " 'LONG_STOP', 'Vans', false, true, 'HIGH', 600)");
            ejecutar(
                    url,
                    "INSERT INTO alert_rule_vehicle_type (type, vehicle_type, rule_id) VALUES"
                            + " ('LONG_STOP', 'VAN', '00000000-0000-0000-0000-000000000001')");
            List<String> alertas = leer(url, ALERTAS);
            List<String> reglas = leer(url, REGLAS);

            liquibase.update(propios, "");

            assertThat(leer(url, ALERTAS)).isEqualTo(alertas);
            assertThat(leer(url, REGLAS)).isEqualTo(reglas);
            assertThat(leer(url, "SELECT count(*) FROM alert WHERE rule_id IS NULL"))
                    .containsExactly("2");

            comprobarDeduplicacion(url);
            comprobarRestriccionesDeReglas(url);

            liquibase.rollback(propios, "");

            assertThat(leer(url, ALERTAS)).isEqualTo(alertas);
            assertThat(leer(url, REGLAS)).isEqualTo(reglas);
            assertThatThrownBy(() -> ejecutar(url, ALERTA.formatted("SPEEDING")))
                    .hasMessageContaining("uk_alert_abierta_por_vehiculo_tipo");
            assertThatThrownBy(() -> ejecutar(url, ALERTA.formatted("ZONE_ENTRY")))
                    .hasMessageContaining("ck_alert_type");

            liquibase.update(propios, "");

            assertThat(leer(url, ALERTAS)).isEqualTo(alertas);
        }
    }

    private void comprobarDeduplicacion(String url) throws SQLException {
        String una = "00000000-0000-0000-0000-00000000000a";
        String otra = "00000000-0000-0000-0000-00000000000b";
        // Sin regla sigue habiendo una abierta por vehículo y tipo (NULLS NOT DISTINCT).
        assertThatThrownBy(() -> ejecutar(url, ALERTA.formatted("SPEEDING")))
                .hasMessageContaining("uk_alert_abierta_por_vehiculo_tipo_regla");
        ejecutar(url, ALERTA_DE_REGLA.formatted("ZONE_ENTRY", una));
        ejecutar(url, ALERTA_DE_REGLA.formatted("ZONE_ENTRY", otra));
        assertThatThrownBy(() -> ejecutar(url, ALERTA_DE_REGLA.formatted("ZONE_ENTRY", una)))
                .hasMessageContaining("uk_alert_abierta_por_vehiculo_tipo_regla");
        assertThatThrownBy(() -> ejecutar(url, ALERTA.formatted("OFF_HOURS")))
                .hasMessageContaining("ck_alert_regla");
        assertThatThrownBy(() -> ejecutar(url, ALERTA_DE_REGLA.formatted("LONG_STOP", una)))
                .hasMessageContaining("ck_alert_regla");
    }

    private void comprobarRestriccionesDeReglas(String url) throws SQLException {
        ejecutar(url, FUERA_DE_HORARIO.formatted("Noches"));
        ejecutar(url, FUERA_DE_HORARIO.formatted("Fines de semana"));
        ejecutar(
                url,
                "INSERT INTO alert_rule_vehicle_type (type, vehicle_type, rule_id) SELECT type,"
                        + " 'VAN', id FROM alert_rule_config WHERE type = 'OFF_HOURS'");
        assertThatThrownBy(
                        () ->
                                ejecutar(
                                        url,
                                        "UPDATE alert_rule_config SET horario_fin = '22:00' WHERE"
                                                + " type = 'OFF_HOURS'"))
                .hasMessageContaining("ck_alert_rule_config_horario");
        assertThatThrownBy(
                        () ->
                                ejecutar(
                                        url,
                                        "UPDATE alert_rule_config SET horario_dias = NULL,"
                                                + " horario_inicio = NULL, horario_fin = NULL WHERE"
                                                + " type = 'OFF_HOURS'"))
                .hasMessageContaining("ck_alert_rule_config_horario_obligatorio");
        assertThatThrownBy(
                        () ->
                                ejecutar(
                                        url,
                                        "INSERT INTO alert_rule_config (id, type, name,"
                                                + " de_fabrica, enabled, severity) VALUES"
                                                + " (gen_random_uuid(), 'ZONE_ENTRY', 'Sin zona',"
                                                + " false, true, 'LOW')"))
                .hasMessageContaining("ck_alert_rule_config_zona_obligatoria");
    }

    private Connection conectar(String url) throws SQLException {
        return DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
    }

    private void ejecutar(String url, String sql) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }

    private List<String> leer(String url, String sql) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement();
                ResultSet filas = sentencia.executeQuery(sql)) {
            var valores = new ArrayList<String>();
            while (filas.next()) {
                valores.add(filas.getString(1));
            }
            return valores;
        }
    }
}
