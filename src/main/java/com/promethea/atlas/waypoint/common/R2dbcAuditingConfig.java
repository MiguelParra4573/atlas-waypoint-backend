package com.promethea.atlas.waypoint.common;

import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.auditing.DateTimeProvider;
import org.springframework.data.domain.ReactiveAuditorAware;
import org.springframework.data.r2dbc.config.EnableR2dbcAuditing;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.oauth2.jwt.Jwt;

/**
 * Rellena {@code createdAt}, {@code updatedAt}, {@code createdBy} y {@code updatedBy} al guardar
 * (H13). Las fechas tienen además un valor por defecto en la base, que solo actúa si alguna vez se
 * inserta por fuera de la aplicación.
 *
 * <p>El autor sale del usuario autenticado. Hasta la Fase 2 no hay autenticación, así que el {@link
 * ReactiveAuditorAware} devuelve vacío y las columnas de autor quedan nulas.
 *
 * <p>El proveedor de fecha es propio porque el de serie entrega {@code LocalDateTime} y la
 * auditoría no sabe convertirlo a {@code OffsetDateTime}, que es el tipo que corresponde a las
 * columnas {@code timestamp with time zone}. Se escribe siempre en UTC.
 */
@Configuration(proxyBeanMethods = false)
@EnableR2dbcAuditing(dateTimeProviderRef = "offsetDateTimeProvider")
public class R2dbcAuditingConfig {

    @Bean
    public ReactiveAuditorAware<UUID> reactiveAuditorAware() {
        return () ->
                ReactiveSecurityContextHolder.getContext()
                        .mapNotNull(SecurityContext::getAuthentication)
                        .mapNotNull(Authentication::getPrincipal)
                        .ofType(Jwt.class)
                        .mapNotNull(Jwt::getSubject)
                        .map(UUID::fromString);
    }

    @Bean
    public DateTimeProvider offsetDateTimeProvider() {
        return () -> Optional.of(OffsetDateTime.now(ZoneOffset.UTC));
    }
}
