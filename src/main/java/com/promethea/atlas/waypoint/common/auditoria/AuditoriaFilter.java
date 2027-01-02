package com.promethea.atlas.waypoint.common.auditoria;

import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.ReactiveSecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;

/**
 * Registra en {@code audit_log} toda escritura autenticada y exitosa (2xx) sobre las rutas de
 * administración. Va dentro de la cadena de seguridad, después de la autorización, para que el
 * contexto de seguridad esté disponible. No es un {@code @Component}: lo arma la cadena de
 * seguridad, porque como bean suelto Spring lo registraría también fuera de ella.
 *
 * <p>El registro no bloquea la respuesta ni la rompe: si falla, se loguea y se sigue.
 */
public class AuditoriaFilter implements WebFilter {

    private static final Logger LOG = LoggerFactory.getLogger(AuditoriaFilter.class);

    private final RegistroDeAuditoria registro;

    public AuditoriaFilter(RegistroDeAuditoria registro) {
        this.registro = registro;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String metodo = exchange.getRequest().getMethod().name();
        String ruta = exchange.getRequest().getPath().value();
        if (AccionAuditada.derivar(metodo, ruta).isEmpty()) {
            return chain.filter(exchange);
        }
        return chain.filter(exchange).then(Mono.defer(() -> auditar(exchange, metodo, ruta)));
    }

    private Mono<Void> auditar(ServerWebExchange exchange, String metodo, String ruta) {
        HttpStatusCode estado = exchange.getResponse().getStatusCode();
        if (estado == null || !estado.is2xxSuccessful()) {
            return Mono.empty();
        }
        AccionAuditada accion =
                AccionAuditada.derivar(metodo, ruta)
                        .orElseThrow()
                        .precisada(exchange.getAttribute(AccionAuditada.ATRIBUTO));
        List<UUID> entidades =
                exchange.getAttributeOrDefault(AccionAuditada.ATRIBUTO_ENTIDADES, List.of());
        return ReactiveSecurityContextHolder.getContext()
                .map(contexto -> actorDe(contexto.getAuthentication()))
                .defaultIfEmpty(Optional.empty())
                .flatMap(
                        actor ->
                                registro.registrar(
                                        actor.orElse(null),
                                        accion,
                                        entidades,
                                        metodo,
                                        ruta,
                                        estado.value()))
                .onErrorResume(
                        error -> {
                            LOG.error(
                                    "No se pudo registrar la auditoria de {} {}",
                                    metodo,
                                    ruta,
                                    error);
                            return Mono.empty();
                        });
    }

    private static Optional<UUID> actorDe(@Nullable Authentication autenticacion) {
        if (autenticacion != null
                && autenticacion.getPrincipal() instanceof Jwt jwt
                && jwt.getSubject() != null) {
            try {
                return Optional.of(UUID.fromString(jwt.getSubject()));
            } catch (IllegalArgumentException e) {
                return Optional.empty();
            }
        }
        return Optional.empty();
    }
}
