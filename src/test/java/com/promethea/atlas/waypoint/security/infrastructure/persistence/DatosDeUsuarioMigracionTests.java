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
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Predicate;
import liquibase.Liquibase;
import liquibase.database.DatabaseFactory;
import liquibase.database.jvm.JdbcConnection;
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
 * Migración 027 sobre una base con usuarios y sesiones de antes. Usa una base propia dentro del
 * mismo Postgres, para aplicar primero lo anterior, sembrar y recién entonces migrar.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class DatosDeUsuarioMigracionTests {

    private static final String BASE = "migracion_datos_de_usuario";
    private static final String MAESTRO = "db/changelog/db.changelog-master.yaml";
    private static final String CAMBIOS = "db/changelog/changes/";
    private static final String MIGRACION = "027-datos-y-accesos-de-usuario.yaml";

    private static final String USUARIOS =
            """
            INSERT INTO app_user (email, full_name, password_hash, role) VALUES
              ('con@flota.com', 'Con Sesiones', 'h', 'ADMIN'),
              ('sin@flota.com', 'Sin Sesiones', 'h', 'SUPERVISOR')
            """;

    /** Dos sesiones: la vieja se renovó hoy; la última en empezar fue la del 10 de diciembre. */
    private static final String SESIONES =
            """
            INSERT INTO refresh_token (user_id, family_id, token_hash, expires_at, created_at)
            SELECT u.id, t.familia::uuid, t.huella, now() + interval '1 day', t.creado::timestamptz
            FROM app_user u,
              (VALUES
                ('00000000-0000-0000-0000-000000000001', 'a', '2026-12-01T10:00:00Z'),
                ('00000000-0000-0000-0000-000000000001', 'b', '2026-12-20T10:00:00Z'),
                ('00000000-0000-0000-0000-000000000002', 'c', '2026-12-10T10:00:00Z'),
                ('00000000-0000-0000-0000-000000000002', 'd', '2026-12-11T10:00:00Z')
              ) AS t(familia, huella, creado)
            WHERE u.email = 'con@flota.com'
            """;

    @Autowired PostgreSQLContainer postgres;

    @Test
    void rellenaElUltimoAccesoYSePuedeDeshacer(@TempDir Path directorio) throws Exception {
        try (Connection conexion = baseNueva()) {
            copiar(directorio, nombre -> nombre.compareTo(MIGRACION) < 0);
            migrar(conexion, directorio);
            ejecutar(conexion, USUARIOS);
            ejecutar(conexion, SESIONES);

            copiar(directorio, MIGRACION::equals);
            migrar(conexion, directorio);

            Map<String, String> accesos = ultimosAccesos(conexion);
            assertThat(accesos.get("con@flota.com")).isEqualTo("2026-12-10 10:00:00");
            assertThat(accesos.get("sin@flota.com")).isNull();
            ejecutar(
                    conexion,
                    "UPDATE app_user SET document = '1710034065'"
                            + " WHERE email = 'con@flota.com'");
            assertThatThrownBy(
                            () ->
                                    ejecutar(
                                            conexion,
                                            "UPDATE app_user SET document = '1710034065'"
                                                    + " WHERE email = 'sin@flota.com'"))
                    .hasMessageContaining("uk_app_user_document");

            conexion.setAutoCommit(true);
            liquibase(conexion, directorio).rollback(2, "");
            conexion.setAutoCommit(true);

            assertThat(columnasNuevas(conexion)).isZero();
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

    private static void ejecutar(Connection conexion, String sql) throws SQLException {
        try (Statement sentencia = conexion.createStatement()) {
            sentencia.execute(sql);
        }
    }

    private static Map<String, String> ultimosAccesos(Connection conexion) throws SQLException {
        Map<String, String> accesos = new LinkedHashMap<>();
        try (Statement sentencia = conexion.createStatement();
                ResultSet filas =
                        sentencia.executeQuery(
                                "SELECT email, to_char(last_login_at AT TIME ZONE 'UTC',"
                                        + " 'YYYY-MM-DD HH24:MI:SS') AS acceso FROM app_user")) {
            while (filas.next()) {
                accesos.put(filas.getString("email"), filas.getString("acceso"));
            }
        }
        return accesos;
    }

    private static int columnasNuevas(Connection conexion) throws SQLException {
        try (Statement sentencia = conexion.createStatement();
                ResultSet filas =
                        sentencia.executeQuery(
                                """
                                SELECT count(*) FROM information_schema.columns
                                WHERE (table_name = 'app_user' AND column_name IN
                                         ('phone', 'job_title', 'document', 'last_login_at',
                                          'temporary_password_expires_at'))
                                   OR (table_name = 'refresh_token'
                                         AND column_name IN ('ip', 'user_agent'))
                                """)) {
            filas.next();
            return filas.getInt(1);
        }
    }
}
