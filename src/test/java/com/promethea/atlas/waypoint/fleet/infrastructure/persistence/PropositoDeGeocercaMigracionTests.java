package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.resource.ClassLoaderResourceAccessor;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** La 029 sobre una base con geocercas, y su vuelta atrás. Usa una base aparte. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class PropositoDeGeocercaMigracionTests {

    private static final String BASE = "migracion_029";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void lasGeocercasExistentesQuedanEnOtherYSeDeshace() throws Exception {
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
            liquibase.update("");
            // La 029 y lo que venga después: se deshace para sembrar como antes de ella.
            int propios =
                    (int)
                            contar(
                                    url,
                                    "databasechangelog WHERE filename >="
                                            + " 'db/changelog/changes/029'");
            liquibase.rollback(propios, "");
            assertThat(columnas(url)).isZero();
            ejecutar(url, "INSERT INTO geofence (name, polygon) VALUES ('Antes', '[]')");

            liquibase.update("");

            assertThat(contar(url, "geofence WHERE purpose = 'OTHER'")).isEqualTo(1);
            assertThatThrownBy(() -> ejecutar(url, "UPDATE geofence SET purpose = 'PARKING'"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("ck_geofence_purpose");

            liquibase.rollback(propios, "");

            assertThat(columnas(url)).isZero();
            assertThat(contar(url, "geofence")).isEqualTo(1);
        }
    }

    private long columnas(String url) throws SQLException {
        return contar(
                url,
                "information_schema.columns WHERE table_name = 'geofence' AND column_name ="
                        + " 'purpose'");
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
