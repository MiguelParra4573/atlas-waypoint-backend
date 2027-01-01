package com.promethea.atlas.waypoint.delivery.infrastructure.persistence;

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

/** La 034: la fila general sembrada, sus restricciones y su vuelta atrás. Usa una base aparte. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class HorarioLaboralMigracionTests {

    private static final String BASE = "migracion_034";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void siembraElGeneralImpideUnSegundoYSeDeshace() throws Exception {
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

            assertThat(contar(url, "work_schedule WHERE center_id IS NULL")).isEqualTo(1);
            assertThat(contar(url, "work_schedule_day")).isEqualTo(5);
            assertThatThrownBy(
                            () ->
                                    ejecutar(
                                            url,
                                            "INSERT INTO work_schedule (load_minutes,"
                                                    + " closing_margin_minutes, notice_minutes,"
                                                    + " service_minutes) VALUES (1, 1, 1, 1)"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("uk_work_schedule_center");
            assertThatThrownBy(
                            () -> ejecutar(url, "UPDATE work_schedule_day SET end_time = '07:00'"))
                    .isInstanceOf(SQLException.class)
                    .hasMessageContaining("ck_work_schedule_day_range");

            int propios =
                    (int)
                            contar(
                                    url,
                                    "databasechangelog WHERE filename >="
                                            + " 'db/changelog/changes/034'");
            liquibase.rollback(propios, "");

            assertThat(
                            contar(
                                    url,
                                    "information_schema.tables WHERE table_name LIKE"
                                            + " 'work_schedule%'"))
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
