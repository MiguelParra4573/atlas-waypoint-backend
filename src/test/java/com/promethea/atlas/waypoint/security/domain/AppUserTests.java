package com.promethea.atlas.waypoint.security.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class AppUserTests {

    private static AppUser usuario(String hash) {
        return AppUser.nuevo("ana@flota.com", "Ana Pérez", hash, "DESPACHADOR");
    }

    @Test
    void correoQuedaEnMinusculas() {
        AppUser creado = AppUser.nuevo("Ana@Flota.COM", "Ana", "hash-falso", "ADMIN");

        assertThat(creado.email()).isEqualTo("ana@flota.com");
    }

    @Test
    void nuevoQuedaActivoYSinIdNiFechas() {
        AppUser creado = usuario("hash-falso");

        assertThat(creado.active()).isTrue();
        assertThat(creado.id()).isNull();
        assertThat(creado.createdAt()).isNull();
        assertThat(creado.updatedAt()).isNull();
    }

    @Test
    void nombreEnBlancoSeRechaza() {
        assertThatThrownBy(() -> AppUser.nuevo("a@b.com", "  ", "hash-falso", "ADMIN"))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void toStringNoContieneElHash() {
        AppUser creado = usuario("hash-secreto");

        assertThat(creado.toString()).doesNotContain("hash-secreto").contains("ana@flota.com");
    }
}
