package com.promethea.atlas.waypoint.security.infrastructure.jwt;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.byLessThan;

import com.promethea.atlas.waypoint.security.application.AccessToken;
import com.promethea.atlas.waypoint.security.application.SecurityProperties;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.time.Clock;
import java.time.Duration;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;
import reactor.test.StepVerifier;

/** Firma con JwtTokenIssuer y lee el resultado con el decoder de verdad, sin Spring. */
class JwtTokenIssuerTests {

    private static final SecurityProperties PROPIEDADES =
            propiedades("secreto-solo-para-pruebas-de-32-caracteres-o-mas");

    private final JwtConfig config = new JwtConfig();
    private final JwtTokenIssuer emisor =
            new JwtTokenIssuer(config.jwtEncoder(PROPIEDADES), PROPIEDADES, Clock.systemUTC());
    private final ReactiveJwtDecoder decoder = config.jwtDecoder(PROPIEDADES);

    private final UUID id = UUID.randomUUID();
    private final AppUser usuario =
            new AppUser(
                    id,
                    "ana@flota.com",
                    "Ana",
                    "hash",
                    "SUPERVISOR",
                    true,
                    false,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null,
                    null);

    @Test
    void elTokenLlevaUsuarioRolYPermisos() {
        AccessToken token =
                emisor.emitir(
                        usuario, EnumSet.of(Permission.VER_OPERACION, Permission.GESTIONAR_FLOTA));

        Jwt jwt = Objects.requireNonNull(decoder.decode(token.value()).block());

        assertThat(jwt.getSubject()).isEqualTo(id.toString());
        assertThat(jwt.getClaimAsString("role")).isEqualTo("SUPERVISOR");
        assertThat(jwt.getClaimAsStringList("permissions"))
                .isEqualTo(List.of("GESTIONAR_FLOTA", "VER_OPERACION"));
    }

    @Test
    void venceALosQuinceMinutos() {
        AccessToken token = emisor.emitir(usuario, EnumSet.of(Permission.VER_OPERACION));

        Jwt jwt = Objects.requireNonNull(decoder.decode(token.value()).block());

        assertThat(Duration.between(jwt.getIssuedAt(), jwt.getExpiresAt()))
                .isEqualTo(Duration.ofMinutes(15));
        assertThat(token.expiresAt().toInstant())
                .isCloseTo(jwt.getExpiresAt(), byLessThan(1, ChronoUnit.SECONDS));
    }

    @Test
    void otroSecretoNoLoValida() {
        AccessToken token = emisor.emitir(usuario, EnumSet.of(Permission.VER_OPERACION));
        ReactiveJwtDecoder otro =
                config.jwtDecoder(propiedades("otro-secreto-distinto-de-32-caracteres-o-mas"));

        StepVerifier.create(otro.decode(token.value())).expectError(BadJwtException.class).verify();
    }

    private static SecurityProperties propiedades(String secreto) {
        return new SecurityProperties(
                secreto,
                Duration.ofMinutes(15),
                Duration.ofDays(7),
                Duration.ofHours(72),
                true,
                "http://localhost:15373",
                List.of("127.0.0.1/32"));
    }
}
