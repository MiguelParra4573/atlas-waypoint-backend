package com.promethea.atlas.waypoint.security.application;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import java.time.Duration;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Las propiedades {@code waypoint.acceso.*}.
 *
 * @param correoActivo si hay servidor de correo; apagado, el alta entrega una contraseña temporal y
 *     la recuperación responde 503
 * @param remitente dirección desde la que salen los correos
 * @param enlaceTtl cuánto sirve el enlace para restablecer la contraseña
 * @param esperaEntreEnlaces tiempo mínimo entre dos correos al mismo usuario
 */
@Validated
@ConfigurationProperties("waypoint.acceso")
public record AccesoProperties(
        boolean correoActivo,
        @NotBlank String remitente,
        @NotNull Duration enlaceTtl,
        @NotNull Duration esperaEntreEnlaces) {}
