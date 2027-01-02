package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import org.springframework.context.annotation.Configuration;
import org.springframework.core.ResolvableType;
import org.springframework.http.codec.ServerCodecConfigurer;
import org.springframework.http.codec.json.JacksonJsonDecoder;
import org.springframework.util.MimeType;
import org.springframework.web.reactive.config.WebFluxConfigurer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Una lista de 500 filas con sus textos al máximo no cabe en los 256 KB que WebFlux lee de un
 * cuerpo. El límite sube solo para ella; las demás peticiones siguen con el de siempre.
 */
@Configuration(proxyBeanMethods = false)
class LimiteDeListaConfig implements WebFluxConfigurer {

    static final int BYTES_MAXIMOS = 1024 * 1024;

    private final JsonMapper json;

    LimiteDeListaConfig(JsonMapper json) {
        this.json = json;
    }

    @Override
    public void configureHttpMessageCodecs(ServerCodecConfigurer codecs) {
        JacksonJsonDecoder lista =
                new JacksonJsonDecoder(json) {
                    @Override
                    public boolean canDecode(ResolvableType tipo, MimeType formato) {
                        return tipo.toClass() == WorkdayPreviewRequest.class
                                && super.canDecode(tipo, formato);
                    }
                };
        lista.setMaxInMemorySize(BYTES_MAXIMOS);
        codecs.customCodecs().register(lista);
    }
}
