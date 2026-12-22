package com.promethea.atlas.waypoint.security.infrastructure.jwt;

import com.promethea.atlas.waypoint.security.application.AccessToken;
import com.promethea.atlas.waypoint.security.application.SecurityProperties;
import com.promethea.atlas.waypoint.security.application.TokenIssuer;
import com.promethea.atlas.waypoint.security.domain.AppUser;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwsHeader;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtClaimsSet;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.JwtEncoderParameters;
import org.springframework.stereotype.Component;

@Component
public class JwtTokenIssuer implements TokenIssuer {

    private final JwtEncoder encoder;
    private final SecurityProperties propiedades;
    private final Clock reloj;

    public JwtTokenIssuer(JwtEncoder encoder, SecurityProperties propiedades, Clock reloj) {
        this.encoder = encoder;
        this.propiedades = propiedades;
        this.reloj = reloj;
    }

    @Override
    public AccessToken emitir(AppUser usuario, Set<Permission> permisos) {
        Instant ahora = reloj.instant();
        Instant vence = ahora.plus(propiedades.accessTtl());
        List<String> nombres = permisos.stream().map(Permission::name).sorted().toList();
        JwtClaimsSet.Builder claims =
                JwtClaimsSet.builder()
                        .subject(String.valueOf(usuario.id()))
                        .issuedAt(ahora)
                        .expiresAt(vence)
                        .claim("role", usuario.role())
                        .claim("permissions", nombres);
        if (usuario.mustChangePassword()) {
            claims.claim(CLAIM_CAMBIO_DE_CLAVE, true);
        }
        JwsHeader encabezado = JwsHeader.with(MacAlgorithm.HS256).build();
        Jwt jwt = encoder.encode(JwtEncoderParameters.from(encabezado, claims.build()));
        return new AccessToken(
                jwt.getTokenValue(), vence.atOffset(ZoneOffset.UTC), usuario.mustChangePassword());
    }
}
