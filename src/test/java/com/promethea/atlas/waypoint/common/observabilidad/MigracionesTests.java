package com.promethea.atlas.waypoint.common.observabilidad;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
import java.sql.SQLException;
import liquibase.Liquibase;
import liquibase.database.Database;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.ValidationFailedException;
import liquibase.resource.DirectoryResourceAccessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.testcontainers.postgresql.PostgreSQLContainer;

/** Liquibase contra Postgres real: se aplican todos los changeSets y uno editado no valida. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class MigracionesTests {

    private static final String CAMBIOS = "db/changelog/changes/";
    private static final String PRIMERO = "001-esquema-inicial.yaml";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void seAplicanTodosLosChangeSets() throws IOException, SQLException {
        int esperados = 0;
        for (Resource archivo :
                new PathMatchingResourcePatternResolver()
                        .getResources("classpath:" + CAMBIOS + "*.yaml")) {
            String texto = archivo.getContentAsString(StandardCharsets.UTF_8);
            esperados += texto.split("- changeSet:", -1).length - 1;
        }

        try (Connection conexion = conectar();
                ResultSet fila =
                        conexion.createStatement()
                                .executeQuery("SELECT count(*) FROM databasechangelog")) {
            fila.next();
            assertThat(fila.getInt(1)).isEqualTo(esperados);
        }
    }

    @Test
    void unChangeSetEditadoNoPasaLaValidacion(@TempDir Path directorio) throws Exception {
        Path cambios = Files.createDirectories(directorio.resolve(CAMBIOS));
        for (Resource archivo :
                new PathMatchingResourcePatternResolver()
                        .getResources("classpath:" + CAMBIOS + "*.yaml")) {
            String nombre = archivo.getFilename();
            String texto = archivo.getContentAsString(StandardCharsets.UTF_8);
            if (PRIMERO.equals(nombre)) {
                texto = texto.replace("Geocerca asignable a vehiculos", "Geocerca EDITADA");
            }
            Files.writeString(cambios.resolve(nombre), texto);
        }
        Files.writeString(
                directorio.resolve("db/changelog/db.changelog-master.yaml"),
                new PathMatchingResourcePatternResolver()
                        .getResource("classpath:db/changelog/db.changelog-master.yaml")
                        .getContentAsString(StandardCharsets.UTF_8));

        try (Connection conexion = conectar()) {
            Database base =
                    DatabaseFactory.getInstance()
                            .findCorrectDatabaseImplementation(new JdbcConnection(conexion));
            Liquibase liquibase =
                    new Liquibase(
                            "db/changelog/db.changelog-master.yaml",
                            new DirectoryResourceAccessor(directorio),
                            base);

            assertThatThrownBy(liquibase::validate)
                    .hasRootCauseInstanceOf(ValidationFailedException.class);
        }
    }

    private Connection conectar() throws SQLException {
        return DriverManager.getConnection(
                postgres.getJdbcUrl(), postgres.getUsername(), postgres.getPassword());
    }
}
