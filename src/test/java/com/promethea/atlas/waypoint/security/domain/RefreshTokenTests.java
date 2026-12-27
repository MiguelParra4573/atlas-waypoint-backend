package com.promethea.atlas.waypoint.security.domain;

import static org.assertj.core.api.Assertions.assertThat;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class RefreshTokenTests {

    private static final OffsetDateTime AHORA =
            OffsetDateTime.of(2026, 12, 12, 10, 0, 0, 0, ZoneOffset.UTC);
    private static final OffsetDateTime VENCE = AHORA.plusDays(7);

    private static final OrigenDeSesion ORIGEN = new OrigenDeSesion(null, null);

    private final UUID usuario = UUID.randomUUID();

    @Test
    void cadaSesionNuevaAbreSuFamilia() {
        RefreshToken uno = RefreshToken.deSesionNueva(usuario, "huella-uno", VENCE, ORIGEN);
        RefreshToken dos = RefreshToken.deSesionNueva(usuario, "huella-dos", VENCE, ORIGEN);

        assertThat(uno.familyId()).isNotEqualTo(dos.familyId());
        assertThat(uno.id()).isNull();
        assertThat(dos.id()).isNull();
        assertThat(uno.userId()).isEqualTo(usuario);
        assertThat(uno.tokenHash()).isEqualTo("huella-uno");
        assertThat(uno.expiresAt()).isEqualTo(VENCE);
    }

    @Test
    void elSiguienteConservaLaFamilia() {
        UUID familia = UUID.randomUUID();
        RefreshToken actual =
                new RefreshToken(
                        UUID.randomUUID(),
                        usuario,
                        familia,
                        "huella",
                        VENCE,
                        AHORA,
                        null,
                        "10.0.0.7",
                        "Firefox",
                        AHORA);
        OffsetDateTime otroVence = VENCE.plusDays(1);

        RefreshToken siguiente = actual.siguiente("otra-huella", otroVence);

        assertThat(siguiente.userId()).isEqualTo(usuario);
        assertThat(siguiente.familyId()).isEqualTo(familia);
        assertThat(siguiente.ip()).isEqualTo("10.0.0.7");
        assertThat(siguiente.userAgent()).isEqualTo("Firefox");
        assertThat(siguiente.tokenHash()).isEqualTo("otra-huella");
        assertThat(siguiente.expiresAt()).isEqualTo(otroVence);
        assertThat(siguiente.id()).isNull();
        assertThat(siguiente.usedAt()).isNull();
        assertThat(siguiente.revokedAt()).isNull();
    }

    @Test
    void vigenteSoloSinUsarSinRevocarYSinVencer() {
        RefreshToken nuevo = RefreshToken.deSesionNueva(usuario, "huella", VENCE, ORIGEN);
        RefreshToken usado =
                new RefreshToken(
                        null,
                        usuario,
                        nuevo.familyId(),
                        "huella",
                        VENCE,
                        AHORA,
                        null,
                        null,
                        null,
                        null);
        RefreshToken revocado =
                new RefreshToken(
                        null,
                        usuario,
                        nuevo.familyId(),
                        "huella",
                        VENCE,
                        null,
                        AHORA,
                        null,
                        null,
                        null);

        assertThat(nuevo.vigente(AHORA)).isTrue();
        assertThat(usado.vigente(AHORA)).isFalse();
        assertThat(revocado.vigente(AHORA)).isFalse();
        assertThat(nuevo.vigente(VENCE)).isFalse();
    }
}
