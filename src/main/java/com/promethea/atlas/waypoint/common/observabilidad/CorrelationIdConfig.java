package com.promethea.atlas.waypoint.common.observabilidad;

import io.micrometer.context.ContextRegistry;
import jakarta.annotation.PostConstruct;
import org.slf4j.MDC;
import org.springframework.context.annotation.Configuration;

/**
 * Conecta el contexto de Reactor con el MDC del log para el correlationId (regla 4 de P17):
 * context-propagation copia la clave al MDC cada vez que la cadena cambia de hilo.
 */
@Configuration(proxyBeanMethods = false)
public class CorrelationIdConfig {

    @PostConstruct
    void registrar() {
        ContextRegistry.getInstance()
                .registerThreadLocalAccessor(
                        CorrelationId.CLAVE,
                        () -> MDC.get(CorrelationId.CLAVE),
                        valor -> MDC.put(CorrelationId.CLAVE, valor),
                        () -> MDC.remove(CorrelationId.CLAVE));
    }
}
