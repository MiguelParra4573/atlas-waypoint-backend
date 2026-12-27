package com.promethea.atlas.waypoint.security.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Las propiedades {@code waypoint.security.*} de {@code application.properties}. Se validan al
 * arrancar: sin {@code WAYPOINT_JWT_SECRET}, o con uno de menos de 32 caracteres, la aplicación no
 * arranca. 32 es el mínimo de HS256, que pide una clave de 256 bits.
 *
 * @param jwtSecret secreto que firma y valida los access tokens
 * @param accessTtl cuánto dura un access token
 * @param refreshTtl cuánto dura un refresh token desde que se emite
 * @param temporaryPasswordTtl cuánto sirve una contraseña temporal sin usar
 * @param cookieSecure si la cookie del refresh token exige HTTPS
 * @param frontendOrigin el único origen que CORS acepta
 * @param internalNetworks redes que pueden leer {@code /actuator/**}
 */
@Validated
@ConfigurationProperties("waypoint.security")
public record SecurityProperties(
        @NotBlank @Size(min = 32) String jwtSecret,
        @NotNull Duration accessTtl,
        @NotNull Duration refreshTtl,
        @NotNull Duration temporaryPasswordTtl,
        boolean cookieSecure,
        @NotBlank String frontendOrigin,
        @NotEmpty List<String> internalNetworks) {

    /** Sin el secreto, para que no termine en un log. */
    @Override
    public String toString() {
        return "SecurityProperties{"
                + "accessTtl="
                + accessTtl
                + ", refreshTtl="
                + refreshTtl
                + ", temporaryPasswordTtl="
                + temporaryPasswordTtl
                + ", frontendOrigin='"
                + frontendOrigin
                + "'}";
    }
}
