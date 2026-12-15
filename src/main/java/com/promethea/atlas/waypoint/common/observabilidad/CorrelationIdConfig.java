package com.promethea.atlas.waypoint.common.observabilidad;

import org.springframework.context.annotation.Configuration;

/*
ESQUELETO · CorrelationIdConfig
Qué es     Conecta el contexto de Reactor con el MDC del log, para el correlationId (regla 4 de P17).
Declara    `@Configuration(proxyBeanMethods = false) public class CorrelationIdConfig`
Orden      Dentro del cuerpo: 1 registrar.
Terminaste CorrelationIdFilterTests.elIdApareceEnElLog pasa. Al terminar, borra este comentario.
Concepto   MDC. Un mapa por hilo que Logback imprime en cada línea: %X{correlationId} en
           logging.pattern.correlation. context-propagation copia la clave del contexto de Reactor
           al MDC cada vez que el Mono cambia de hilo, si alguien le dice cómo leerla y escribirla:
           eso es un ThreadLocalAccessor.
*/
@Configuration(proxyBeanMethods = false)
public class CorrelationIdConfig {

    /*
    1 · registrar
    Firma     @PostConstruct void registrar()   o un constructor; las dos corren una vez al arrancar.
    Hace      Registra un accesor con la clave CorrelationId.CLAVE que lee MDC.get, escribe
              MDC.put y limpia MDC.remove, siempre con esa misma clave.
    Ejemplo   Lo mismo con otra clave:
              ContextRegistry.getInstance().registerThreadLocalAccessor(
                  "idioma", () -> MDC.get("idioma"), v -> MDC.put("idioma", v),
                  () -> MDC.remove("idioma"));
    Pista     ContextRegistry es de io.micrometer.context, y MDC de org.slf4j.
    */
}
