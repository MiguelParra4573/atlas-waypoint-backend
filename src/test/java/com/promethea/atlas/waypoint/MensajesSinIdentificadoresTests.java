package com.promethea.atlas.waypoint;

import static com.promethea.atlas.waypoint.ClasesDelProyecto.CLASES;
import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.common.ErrorDeNegocio;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitedException;
import com.tngtech.archunit.core.domain.JavaModifier;
import java.io.IOException;
import java.lang.reflect.Constructor;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;

/**
 * Los mensajes que llegan a la persona no llevan identificadores ni nombres internos. Se arma cada
 * excepción expuesta por la API con datos de muestra y se revisa su texto.
 */
class MensajesSinIdentificadoresTests {

    private static final UUID ID = UUID.fromString("fec542de-77ea-464f-824d-4d6ecc53b442");

    private static final Pattern TECNICO =
            Pattern.compile(
                    "[0-9a-fA-F]{8}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{4}-[0-9a-fA-F]{12}"
                            + "|\\b[A-Z]+_[A-Z_]+\\b"
                            + "|\\d{4}-\\d{2}-\\d{2}T|\\bPT\\d"
                            + "|\\bnull\\b|Exception");

    /** Concatenar una variable que se llama como un identificador dentro de un texto. */
    private static final Pattern ID_EN_TEXTO =
            Pattern.compile("\"\\s*\\+\\s*(id|\\w+Id)\\b(?!\\()|\\b(id|\\w+Id)\\s*\\+\\s*\"");

    /** No llegan a la API: un {@code toString} y el consumidor de Kafka. */
    private static final List<String> FUERA_DE_LA_API =
            List.of("AppUser.java", "VehiculoDesconocidoException.java");

    @Test
    void ningunaExcepcionExpuestaMuestraIdentificadoresNiEnums() throws Exception {
        List<String> mensajes = new ArrayList<>();
        for (var clase : CLASES) {
            boolean expuesta =
                    clase.isAssignableTo(ErrorDeNegocio.class)
                            || clase.isAssignableTo(RateLimitedException.class);
            if (!expuesta || clase.getModifiers().contains(JavaModifier.ABSTRACT)) {
                continue;
            }
            for (Constructor<?> constructor : clase.reflect().getDeclaredConstructors()) {
                constructor.setAccessible(true);
                mensajes.addAll(mensajesDe(constructor));
            }
        }

        assertThat(mensajes).hasSizeGreaterThan(50);
        assertThat(mensajes).filteredOn(m -> TECNICO.matcher(m).find()).isEmpty();
    }

    @Test
    void ningunTextoDeErrorConcatenaUnIdentificador() throws IOException {
        List<String> culpables = new ArrayList<>();
        try (Stream<Path> archivos = Files.walk(Path.of("src/main/java"))) {
            for (Path archivo : archivos.filter(a -> a.toString().endsWith(".java")).toList()) {
                String codigo = Files.readString(archivo);
                if (!FUERA_DE_LA_API.contains(String.valueOf(archivo.getFileName()))
                        && codigo.contains("Exception")
                        && ID_EN_TEXTO.matcher(codigo).find()) {
                    culpables.add(archivo.toString());
                }
            }
        }

        assertThat(culpables).isEmpty();
    }

    /** Un mensaje por cada constante de los parámetros que son enum. */
    private static List<String> mensajesDe(Constructor<?> constructor) throws Exception {
        Class<?>[] tipos = constructor.getParameterTypes();
        int variantes = 1;
        for (Class<?> tipo : tipos) {
            if (tipo.isEnum()) {
                variantes = Math.max(variantes, tipo.getEnumConstants().length);
            }
        }
        List<String> mensajes = new ArrayList<>();
        for (int i = 0; i < variantes; i++) {
            Object[] argumentos = new Object[tipos.length];
            for (int p = 0; p < tipos.length; p++) {
                argumentos[p] = muestra(tipos[p], i);
            }
            mensajes.add(((Throwable) constructor.newInstance(argumentos)).getMessage());
        }
        return mensajes;
    }

    private static Object muestra(Class<?> tipo, int variante) {
        if (tipo.isEnum()) {
            Object[] valores = tipo.getEnumConstants();
            return valores[variante % valores.length];
        }
        if (tipo == UUID.class || tipo == Object.class) {
            return ID;
        }
        if (tipo == String.class) {
            return "PBA-1234";
        }
        if (tipo == int.class) {
            return 10;
        }
        if (tipo == List.class) {
            return List.of("CAMION");
        }
        if (tipo == LocalDate.class) {
            return LocalDate.of(2026, 1, 1);
        }
        if (tipo == OffsetDateTime.class) {
            return OffsetDateTime.parse("2026-01-01T10:00:00Z");
        }
        if (tipo == Duration.class) {
            return Duration.ofSeconds(30);
        }
        throw new IllegalStateException("Falta un dato de muestra para " + tipo);
    }
}
