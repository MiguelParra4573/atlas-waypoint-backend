package com.promethea.atlas.waypoint.security.infrastructure.crypto;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

class SecureRandomTemporaryPasswordGeneratorTests {

    private final SecureRandomTemporaryPasswordGenerator generador =
            new SecureRandomTemporaryPasswordGenerator();

    @Test
    void generaDieciseisCaracteresSinSimbolosQueConfundan() {
        String temporal = generador.generar();

        assertThat(temporal).hasSize(16).matches("[A-Za-z0-9_-]+");
    }

    @Test
    void cadaLlamadaDevuelveUnTextoDistinto() {
        Set<String> generadas = new HashSet<>();
        for (int i = 0; i < 100; i++) {
            generadas.add(generador.generar());
        }

        assertThat(generadas).hasSize(100);
    }
}
