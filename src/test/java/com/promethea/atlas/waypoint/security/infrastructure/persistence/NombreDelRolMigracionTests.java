package com.promethea.atlas.waypoint.security.infrastructure.persistence;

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
import java.sql.Statement;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Predicate;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
import liquibase.exception.LiquibaseException;
import liquibase.resource.DirectoryResourceAccessor;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.testcontainers.postgresql.PostgreSQLContainer;

/**
 * Migración 023 sobre una base que ya tiene un rol creado a mano. Usa una base propia dentro del
 * mismo Postgres, para aplicar primero lo anterior, sembrar el rol y recién entonces migrar.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class NombreDelRolMigracionTests {

    private static final String BASE = "migracion_nombre_del_rol";
    private static final String MAESTRO = "db/changelog/db.changelog-master.yaml";
    private static final String CAMBIOS = "db/changelog/changes/";
    private static final String MIGRACION = "023-nombre-del-rol.yaml";

    @Autowired PostgreSQLContainer postgres;

    @Test
    void daNombreALosRolesQueYaExistianYSePuedeDeshacer(@TempDir Path directorio) throws Exception {
        try (Connection conexion = baseNueva()) {
            copiar(directorio, nombre -> nombre.compareTo(MIGRACION) < 0);
            migrar(conexion, directorio);
            ejecutar(conexion, "INSERT INTO role (code, description) VALUES ('AUDITOR', 'Audita')");

            copiar(directorio, MIGRACION::equals);
            migrar(conexion, directorio);

            assertThat(nombres(conexion))
                    .containsExactlyInAnyOrderEntriesOf(
                            Map.of(
                                    "ADMIN", "Administrador",
                                    "DESPACHADOR", "Despachador",
                                    "SUPERVISOR", "Supervisor",
                                    "AUDITOR", "AUDITOR"));
            assertThatThrownBy(
                            () ->
                                    ejecutar(
                                            conexion,
                                            "UPDATE role SET name = '  ' WHERE code = 'AUDITOR'"))
                    .hasMessageContaining("ck_role_name_no_vacio");

            conexion.setAutoCommit(true);
            deshacerLaUltima(conexion, directorio);
            assertThatThrownBy(() -> nombres(conexion)).isInstanceOf(SQLException.class);
        }
    }

    private Connection baseNueva() throws SQLException {
        try (Connection principal = conectar(postgres.getJdbcUrl())) {
            ejecutar(principal, "DROP DATABASE IF EXISTS " + BASE);
            ejecutar(principal, "CREATE DATABASE " + BASE);
        }
        return conectar(
                postgres.getJdbcUrl().replace("/" + postgres.getDatabaseName(), "/" + BASE));
    }

    private Connection conectar(String url) throws SQLException {
        return DriverManager.getConnection(url, postgres.getUsername(), postgres.getPassword());
    }

    private static void copiar(Path directorio, Predicate<String> cuales) throws IOException {
        var recursos = new PathMatchingResourcePatternResolver();
        Path cambios = Files.createDirectories(directorio.resolve(CAMBIOS));
        for (Resource archivo : recursos.getResources("classpath:" + CAMBIOS + "*.yaml")) {
            String nombre = archivo.getFilename();
            if (nombre != null && cuales.test(nombre)) {
                Files.writeString(
                        cambios.resolve(nombre),
                        archivo.getContentAsString(StandardCharsets.UTF_8));
            }
        }
        Files.writeString(
                directorio.resolve(MAESTRO),
                recursos.getResource("classpath:" + MAESTRO)
                        .getContentAsString(StandardCharsets.UTF_8));
    }

    private static Liquibase liquibase(Connection conexion, Path directorio) throws Exception {
        return new Liquibase(
                MAESTRO,
                new DirectoryResourceAccessor(directorio),
                DatabaseFactory.getInstance()
                        .findCorrectDatabaseImplementation(new JdbcConnection(conexion)));
    }

    private static void migrar(Connection conexion, Path directorio) throws Exception {
        liquibase(conexion, directorio).update("");
        conexion.setAutoCommit(true);
    }

    private static void deshacerLaUltima(Connection conexion, Path directorio) throws Exception {
        try {
            liquibase(conexion, directorio).rollback(1, "");
        } catch (LiquibaseException error) {
            throw new AssertionError("La 023 no se pudo deshacer", error);
        }
        conexion.setAutoCommit(true);
    }

    private static void ejecutar(Connection conexion, String sql) throws SQLException {
        try (Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }

    private static Map<String, String> nombres(Connection conexion) throws SQLException {
        Map<String, String> nombres = new TreeMap<>();
        try (Statement sentencia = conexion.createStatement();
                ResultSet filas = sentencia.executeQuery("SELECT code, name FROM role")) {
            while (filas.next()) {
                nombres.put(filas.getString("code"), filas.getString("name"));
            }
        }
        return nombres;
    }
}
