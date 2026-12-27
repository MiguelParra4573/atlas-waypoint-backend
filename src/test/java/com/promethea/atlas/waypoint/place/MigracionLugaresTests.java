package com.promethea.atlas.waypoint.place;

import static org.assertj.core.api.Assertions.assertThat;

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

/** La 028 se aplica, se deshace sin dejar nada y se vuelve a aplicar. Usa una base aparte. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionLugaresTests {

    private static final String BASE = "migracion_028";

    /** Los change sets de {@code 028-lugares.yaml}. */
    private static final int PROPIOS = 3;

    @Autowired PostgreSQLContainer postgres;

    @Test
    void seAplicaSeDeshaceYSeVuelveAAplicar() throws Exception {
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
            // Deshace la 028 y lo que se haya agregado después.
            int despues = contar(url, "databasechangelog WHERE filename >= '" + PREFIJO + "028'");
            assertThat(despues).isGreaterThanOrEqualTo(PROPIOS);

            liquibase.rollback(despues, "");

            assertThat(contar(url, "pg_extension WHERE extname IN ('pg_trgm', 'unaccent')"))
                    .isZero();
            assertThat(contar(url, "information_schema.tables WHERE table_name = 'place'"))
                    .isZero();
            assertThat(contar(url, "pg_proc WHERE proname LIKE 'place\\_%'")).isZero();

            liquibase.update("");

            assertThat(contar(url, "information_schema.tables WHERE table_name = 'place'"))
                    .isEqualTo(1);
        }
    }

    private static final String PREFIJO = "db/changelog/changes/";

    private Connection conectar(String url) throws SQLException {
        return DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
    }

    private void ejecutar(String url, String sql) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }

    private int contar(String url, String desde) throws SQLException {
        try (Connection conexion = conectar(url);
                Statement sentencia = conexion.createStatement();
                ResultSet fila = sentencia.executeQuery("SELECT count(*) FROM " + desde)) {
            fila.next();
            return fila.getInt(1);
        }
    }
}
