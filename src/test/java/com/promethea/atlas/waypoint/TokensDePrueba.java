package com.promethea.atlas.waypoint;

import com.promethea.atlas.waypoint.security.domain.Permission;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.UUID;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;

/**
 * Firma access tokens para las pruebas con el secreto de {@code src/test/resources/config}, sin
 * pasar por el login. Llevan los permisos que pida la prueba y no llevan {@code sub}: así no hace
 * falta que el usuario exista en la base, y las columnas de autor quedan nulas.
 */
public class TokensDePrueba {

    private final JwtEncoder encoder;

    TokensDePrueba(String secreto) {
        this.encoder =
                NimbusJwtEncoder.withSecretKey(
                                new SecretKeySpec(
                                        secreto.getBytes(StandardCharsets.UTF_8), "HmacSHA256"))
                        .algorithm(MacAlgorithm.HS256)
                        .build();
    }

    /** Un token vigente con todos los permisos. */
    public String conTodos() {
        return con(Arrays.asList(Permission.values()));
    }

    /** Un token vigente con esos permisos y ninguno más. */
    public String con(Collection<Permission> permisos) {
        return firmar(permisos, Instant.now().plus(Duration.ofHours(1)));
    }

    /**
     * Un token vigente de un usuario concreto: lleva su id en {@code sub}, para las rutas que
     * atribuyen el acto a quien lo hizo, como reconocer una alerta.
     */
    public String deUsuario(UUID usuario, Collection<Permission> permisos) {
        Instant vence = Instant.now().plus(Duration.ofHours(1));
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .subject(usuario.toString())
                        .issuedAt(vence.minus(Duration.ofHours(1)))
                        .expiresAt(vence)
                        .claim("role", "PRUEBA")
                        .claim("permissions", permisos.stream().map(Enum::name).toList())
                        .build();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }

    /** Un token con todos los permisos que vence dentro de esa duración. */
    public String queVenceEn(Duration vigencia) {
        return firmar(List.of(Permission.values()), Instant.now().plus(vigencia));
    }

    /** Un token bien firmado que venció hace diez minutos. */
    public String vencido() {
        return firmar(List.of(Permission.values()), Instant.now().minus(Duration.ofMinutes(10)));
    }

    private String firmar(Collection<Permission> permisos, Instant vence) {
        JwtClaimsSet claims =
                JwtClaimsSet.builder()
                        .issuedAt(vence.minus(Duration.ofHours(1)))
                        .expiresAt(vence)
                        .claim("role", "PRUEBA")
                        .claim("permissions", permisos.stream().map(Enum::name).toList())
                        .build();
        return encoder.encode(
                        JwtEncoderParameters.from(
                                JwsHeader.with(MacAlgorithm.HS256).build(), claims))
                .getTokenValue();
    }
}
