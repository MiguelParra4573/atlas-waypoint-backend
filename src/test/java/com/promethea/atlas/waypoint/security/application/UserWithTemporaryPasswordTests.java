package com.promethea.atlas.waypoint.security.application;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.security.domain.AppUser;
import org.junit.jupiter.api.Test;

class UserWithTemporaryPasswordTests {

    @Test
    void toStringNoContieneLaTemporalNiElHash() {
        AppUser usuario = AppUser.nuevo("ana@flota.com", "Ana", "hash-secreto", "ADMIN");

        String texto = new UserWithTemporaryPassword(usuario, "temporal-secreta").toString();

        assertThat(texto)
                .doesNotContain("temporal-secreta")
                .doesNotContain("hash-secreto")
                .contains("ana@flota.com");
    }
}
