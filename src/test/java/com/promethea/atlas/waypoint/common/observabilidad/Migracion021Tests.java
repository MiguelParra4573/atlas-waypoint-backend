package com.promethea.atlas.waypoint.common.observabilidad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.nio.charset.StandardCharsets;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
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

/** La 021 sobre una base con vehículos, y su vuelta atrás. Usa una base aparte. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class Migracion021Tests {

    private static final String BASE = "migracion_021";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void conservaLosVehiculosExistentesYSeDeshace() throws Exception {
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
            if (nombre.startsWith("021-")) {
                propios += cuantos;
            } else if (nombre.compareTo("021-") < 0) {
                previos += cuantos;
            }
        }

        ejecutar(postgres.getJdbcUrl(), "DROP DATABASE IF EXISTS " + BASE);
        ejecutar(postgres.getJdbcUrl(), "CREATE DATABASE " + BASE);
        String url = postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + BASE);

        try (Connection conexion = conectar(url)) {
            var liquibase =
                    new Liquibase(
                            "db/changelog/db.changelog-master.yaml",
                            new ClassLoaderResourceAccessor(),
                            DatabaseFactory.getInstance()
                                    .findCorrectDatabaseImplementation(
                                            new JdbcConnection(conexion)));
            liquibase.update(previos, "");
            ejecutar(url, "INSERT INTO vehicle (plate, type) VALUES ('PBA1234', 'VAN')");

            liquibase.update(propios, "");

            assertThat(contar(url, "vehicle WHERE NOT pico_placa_exento")).isEqualTo(1);
            assertThat(contar(url, "holiday WHERE kind = 'FERIADO'")).isEqualTo(11);
            for (String invalido :
                    new String[] {
                        "pico_placa_exento = true",
                        "pico_placa_exento = true, pico_placa_motivo = '  '",
                        "pico_placa_motivo = 'x'",
                        "pico_placa_exento_hasta = '2027-01-01'"
                    }) {
                assertThatThrownBy(() -> ejecutar(url, "UPDATE vehicle SET " + invalido))
                        .isInstanceOf(SQLException.class)
                        .hasMessageContaining("ck_vehicle_pico_placa");
            }

            liquibase.rollback(propios, "");

            assertThat(contar(url, "vehicle")).isEqualTo(1);
            assertThat(
                            contar(
                                    url,
                                    "information_schema.columns WHERE table_name = 'vehicle' AND"
                                            + " column_name LIKE 'pico_placa%'"))
                    .isZero();
            assertThat(contar(url, "information_schema.tables WHERE table_name = 'holiday'"))
                    .isZero();
        }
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

    private long contar(String url, String desde) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement();
                ResultSet fila = sentencia.executeQuery("SELECT count(*) FROM " + desde)) {
            fila.next();
            return fila.getLong(1);
        }
    }
}
