package com.promethea.atlas.waypoint.place;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.io.OutputStreamWriter;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.zip.GZIPInputStream;
import java.util.zip.GZIPOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * {@code deploy/scripts/cargar-lugares.sql} con el psql del contenedor, como se corre en local y en
 * producción. Usa un archivo de prueba con las mismas columnas que el real.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class CargaDeLugaresTests {

    private static final Path SCRIPT = Path.of("deploy/scripts/cargar-lugares.sql");
    private static final Path REAL = Path.of("deploy/datos-mapa/lugares.csv.gz");

    @Autowired PostgreSQLContainer postgres;
    @Autowired DatabaseCleaner limpiador;
    @Autowired DatabaseClient db;

    @TempDir Path carpeta;

    @BeforeEach
    void limpiar() {
        limpiador.limpiar();
    }

    @Test
    void cargarDosVecesDejaElMismoCatalogoYUnArchivoMaloNoLoVacia() throws Exception {
        ExecResult primera = cargar(1200);
        assertThat(primera.getExitCode()).as(primera.getStderr()).isZero();
        assertThat(contar("place")).isEqualTo(1200);
        assertThat(contar("place WHERE search_name = 'rio amasonas 7'")).isEqualTo(1);
        assertThat(contar("place WHERE search_text = ' rio amasonas 7 inaquito'")).isEqualTo(1);

        ExecResult segunda = cargar(1100);
        assertThat(segunda.getExitCode()).as(segunda.getStderr()).isZero();
        assertThat(contar("place")).isEqualTo(1100);

        assertThat(cargar(3).getExitCode()).isNotZero();
        assertThat(contar("place")).isEqualTo(1100);
    }

    /** El archivo de prueba imita la cabecera del real: si el generador la cambia, falla aquí. */
    @Test
    void elArchivoRealTieneLasColumnasQueCargaElScript() throws IOException {
        try (var lector =
                new BufferedReader(
                        new InputStreamReader(
                                new GZIPInputStream(Files.newInputStream(REAL)),
                                StandardCharsets.UTF_8))) {
            assertThat(lector.readLine()).isEqualTo(CABECERA);
        }
    }

    private static final String CABECERA =
            "name,kind,sector,lat,lon,min_lat,min_lon,max_lat,max_lon,rank";

    private ExecResult cargar(int filas) throws IOException, InterruptedException {
        Path datos = carpeta.resolve("lugares.csv.gz");
        try (Writer salida =
                new OutputStreamWriter(
                        new GZIPOutputStream(Files.newOutputStream(datos)),
                        StandardCharsets.UTF_8)) {
            salida.write(CABECERA + "\n");
            for (int i = 0; i < filas; i++) {
                salida.write(
                        "Río Amazonas "
                                + i
                                + ",STREET,Iñaquito,-0.18,-78.48,-0.181,-78.481,-0.179,-78.479,6\n");
            }
        }
        postgres.copyFileToContainer(MountableFile.forHostPath(datos), "/tmp/lugares.csv.gz");
        postgres.copyFileToContainer(MountableFile.forHostPath(SCRIPT), "/tmp/cargar-lugares.sql");
        return postgres.execInContainer(
                "psql",
                "-U",
                postgres.getUsername(),
                "-d",
                postgres.getDatabaseName(),
                "-f",
                "/tmp/cargar-lugares.sql");
    }

    private long contar(String desde) {
        return db.sql("SELECT count(*) AS total FROM " + desde)
                .map(fila -> fila.get("total", Long.class))
                .one()
                .block();
    }
}
