package com.promethea.atlas.waypoint;

import java.nio.file.Path;
import java.util.concurrent.Callable;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * Corre un script SQL con el {@code psql} del contenedor de pruebas, como se hace a mano en local y
 * en producción. Reintenta cada llamada: con Podman en Windows, la primera tras un rato sin usar la
 * API puede caer en una conexión ya cerrada. Los scripts que se prueban se pueden repetir.
 */
public final class PsqlDelContenedor {

    private static final int INTENTOS = 3;

    private PsqlDelContenedor() {}

    public static void copiar(PostgreSQLContainer postgres, Path archivo, String destino)
            throws Exception {
        reintentando(
                () -> {
                    postgres.copyFileToContainer(MountableFile.forHostPath(archivo), destino);
                    return destino;
                });
    }

    public static ExecResult ejecutar(PostgreSQLContainer postgres, String script)
            throws Exception {
        return reintentando(
                () ->
                        postgres.execInContainer(
                                "psql",
                                "-U",
                                postgres.getUsername(),
                                "-d",
                                postgres.getDatabaseName(),
                                "-f",
                                script));
    }

    private static <T> T reintentando(Callable<T> llamada) throws Exception {
        for (int intento = 1; intento < INTENTOS; intento++) {
            try {
                return llamada.call();
            } catch (InterruptedException e) {
                throw e;
            } catch (Exception e) {
                // Se reintenta con una conexión nueva.
            }
        }
        return llamada.call();
    }
}
