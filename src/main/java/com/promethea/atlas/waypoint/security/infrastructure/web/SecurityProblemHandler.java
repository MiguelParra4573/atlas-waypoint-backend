package com.promethea.atlas.waypoint.security.infrastructure.web;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ProblemDetail;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.server.ServerAuthenticationEntryPoint;
import org.springframework.security.web.server.authorization.ServerAccessDeniedHandler;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;
import tools.jackson.databind.json.JsonMapper;

@Component
public class SecurityProblemHandler
        implements ServerAuthenticationEntryPoint, ServerAccessDeniedHandler {

    private final JsonMapper jsonMapper;

    public SecurityProblemHandler(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    @Override
    public Mono<Void> commence(ServerWebExchange exchange, AuthenticationException error) {
        exchange.getResponse().getHeaders().add("WWW-Authenticate", "Bearer");
        return escribir(exchange, HttpStatus.UNAUTHORIZED, "Falta un token de acceso válido");
    }

    @Override
    public Mono<Void> handle(ServerWebExchange exchange, AccessDeniedException denegado) {
        return escribir(exchange, HttpStatus.FORBIDDEN, "No tienes permiso para esta acción");
    }

    private Mono<Void> escribir(ServerWebExchange exchange, HttpStatus estado, String detalle) {
        exchange.getResponse().setStatusCode(estado);
        exchange.getResponse().getHeaders().setContentType(MediaType.APPLICATION_PROBLEM_JSON);
        byte[] bytes =
                jsonMapper.writeValueAsBytes(ProblemDetail.forStatusAndDetail(estado, detalle));
        return exchange.getResponse()
                .writeWith(Mono.just(exchange.getResponse().bufferFactory().wrap(bytes)));
    }
}
