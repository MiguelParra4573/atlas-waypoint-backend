package com.promethea.atlas.waypoint.security.infrastructure.jwt;

import com.promethea.atlas.waypoint.security.application.SecurityProperties;
import java.nio.charset.StandardCharsets;
import javax.crypto.SecretKey;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.JwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusJwtEncoder;
import org.springframework.security.oauth2.jwt.NimbusReactiveJwtDecoder;
import org.springframework.security.oauth2.jwt.ReactiveJwtDecoder;

@Configuration(proxyBeanMethods = false)
public class JwtConfig {

    private static SecretKey clave(SecurityProperties propiedades) {
        return new SecretKeySpec(
                propiedades.jwtSecret().getBytes(StandardCharsets.UTF_8), "HmacSHA256");
    }

    @Bean
    public JwtEncoder jwtEncoder(SecurityProperties propiedades) {
        return NimbusJwtEncoder.withSecretKey(clave(propiedades))
                .algorithm(MacAlgorithm.HS256)
                .build();
    }

    @Bean
    public ReactiveJwtDecoder jwtDecoder(SecurityProperties propiedades) {
        return NimbusReactiveJwtDecoder.withSecretKey(clave(propiedades))
                .macAlgorithm(MacAlgorithm.HS256)
                .build();
    }
}
