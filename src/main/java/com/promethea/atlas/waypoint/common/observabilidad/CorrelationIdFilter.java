package com.promethea.atlas.waypoint.common.observabilidad;

import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;

/*
ESQUELETO · CorrelationIdFilter
Qué es     Filtro HTTP que le da un correlationId a cada petición y lo deja visible en los logs y
           en la respuesta (etapa 7 de P17).
Declara    `@Component @Order(Ordered.HIGHEST_PRECEDENCE) public class CorrelationIdFilter
           implements WebFilter`
Orden      Dentro del cuerpo: 1 filter.
Terminaste CorrelationIdFilterTests pasa entera. Al terminar, borra este comentario.
Concepto   Contexto de Reactor. En WebFlux una petición salta de hilo en hilo, así que guardar el id
           en una variable del hilo no sirve. El contexto viaja con el Mono, de abajo hacia arriba:
           contextWrite lo escribe y todo lo que corre antes en la cadena lo ve. Con
           spring.reactor.context-propagation=auto y el accesor de CorrelationIdConfig, cada línea
           de log del Mono lleva el id.
Por qué    HIGHEST_PRECEDENCE: corre antes que la cadena de seguridad, así un 401 también lleva id.
*/
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class CorrelationIdFilter {

    /*
    1 · filter
    Firma     @Override public Mono<Void> filter(ServerWebExchange exchange, WebFilterChain chain)
    Hace      1. String recibido: exchange.getRequest().getHeaders().getFirst(CorrelationId.CABECERA_HTTP).
              2. String id: recibido si CorrelationId.esValido(recibido); si no, UUID.randomUUID()
                 en texto.
              3. Agrega id a la respuesta: exchange.getResponse().getHeaders().set con la misma
                 cabecera. Va antes de chain.filter, porque después la respuesta ya puede estar
                 enviada.
              4. Devuelve chain.filter(exchange).contextWrite(Context.of(CorrelationId.CLAVE, id)).
    Ejemplo   Escribir y leer el contexto, con un idioma:
              Mono.deferContextual(ctx -> Mono.just("idioma: " + ctx.get("idioma")))
                  .contextWrite(Context.of("idioma", "es"));   // da "idioma: es"
    Ojo       contextWrite va al final de la cadena y no al principio: el contexto sube, no baja.
    */
}
