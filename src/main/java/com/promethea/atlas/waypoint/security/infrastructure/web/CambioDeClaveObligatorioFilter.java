package com.promethea.atlas.waypoint.security.infrastructure.web;

import com.promethea.atlas.waypoint.security.application.TokenIssuer;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Corta con 403 {@code PASSWORD_CHANGE_REQUIRED} toda ruta protegida cuando el token de acceso
 * lleva el claim {@code pwdChange}, salvo las que sirven para salir de ese estado.
 */
public class CambioDeClaveObligatorioFilter implements WebFilter {

    private static final Set<String> RUTAS_EXENTAS =
            Set.of("/auth/password", "/auth/refresh", "/auth/logout");

    private final SecurityProblemHandler problemas;

    public CambioDeClaveObligatorioFilter(SecurityProblemHandler problemas) {
        this.problemas = problemas;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        if (RUTAS_EXENTAS.contains(exchange.getRequest().getPath().value())) {
            return chain.filter(exchange);
        }
        return ReactiveSecurityContextHolder.getContext()
                .map(contexto -> debeCambiarla(contexto.getAuthentication()))
                .defaultIfEmpty(false)
                .flatMap(
                        bloquea ->
                                bloquea
                                        ? problemas.handle(
                                                exchange, new PasswordChangeRequiredException())
                                        : chain.filter(exchange));
    }

    private static boolean debeCambiarla(@Nullable Authentication autenticacion) {
        return autenticacion instanceof JwtAuthenticationToken jwt
                && Boolean.TRUE.equals(jwt.getToken().getClaim(TokenIssuer.CLAIM_CAMBIO_DE_CLAVE));
    }
}
