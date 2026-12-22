package com.promethea.atlas.waypoint.common.observabilidad;

import java.util.UUID;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import org.springframework.web.server.WebFilter;
import org.springframework.web.server.WebFilterChain;
import reactor.core.publisher.Mono;
import reactor.util.context.Context;

/**
 * Le da un correlationId a cada petición (el que llega si es válido, o uno nuevo) y lo deja en la
 * respuesta y en el contexto de Reactor, de donde pasa al MDC del log. Corre antes que la cadena de
 * seguridad para que un 401 también lleve id.
 */
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter implements WebFilter {

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain) {
        String recibido = exchange.getRequest().getHeaders().getFirst(CorrelationId.CABECERA_HTTP);
        String id =
                recibido != null && CorrelationId.esValido(recibido)
                        ? recibido
                        : UUID.randomUUID().toString();
        exchange.getResponse().getHeaders().set(CorrelationId.CABECERA_HTTP, id);
        return chain.filter(exchange).contextWrite(Context.of(CorrelationId.CLAVE, id));
    }
}
