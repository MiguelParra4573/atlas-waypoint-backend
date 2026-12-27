package com.promethea.atlas.waypoint.telemetry.application;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Las propiedades {@code waypoint.gps.*}: lo que la guía de conexión le dice al instalador.
 *
 * @param phoneUrlBase URL pública del backend para los celulares; vacía si no se definió
 * @param gatewayHost servidor al que apuntan los equipos físicos; vacío si no se definió
 * @param marcas catálogo de marcas por código
 * @param marcasAbiertas códigos de las marcas cuyo puerto publica la plataforma, en el orden en que
 *     se muestran
 */
@ConfigurationProperties("waypoint.gps")
public record GpsProperties(
        @DefaultValue("") String phoneUrlBase,
        @DefaultValue("") String gatewayHost,
        @DefaultValue Map<String, Marca> marcas,
        @DefaultValue List<String> marcasAbiertas) {

    /**
     * Una marca de equipos GPS.
     *
     * @param nombre cómo la conoce quien instala; la relación con el protocolo es orientativa
     * @param protocolo protocolo de Traccar
     * @param puerto puerto de ese protocolo en Traccar
     */
    public record Marca(String nombre, String protocolo, int puerto) {}

    public GpsProperties {
        phoneUrlBase = phoneUrlBase.strip().replaceAll("/+$", "");
        gatewayHost = gatewayHost.strip();
        for (String codigo : marcasAbiertas) {
            Objects.requireNonNull(
                    marcas.get(codigo),
                    () -> "waypoint.gps.marcas-abiertas nombra una marca sin definir: " + codigo);
        }
    }
}
