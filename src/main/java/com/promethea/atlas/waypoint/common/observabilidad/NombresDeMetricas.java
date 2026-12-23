package com.promethea.atlas.waypoint.common.observabilidad;

/**
 * Los nombres de las métricas del pipeline (P17, sección Métricas). Viven en un solo lugar porque
 * los usan tres: el módulo que cuenta, el tablero {@code platform/monitoring/grafana/dashboards/
 * pipeline.json} y la ruta de implementación. Prometheus cambia los puntos por guiones bajos y le
 * agrega {@code _total} a los contadores: {@code telemetria.dlt} se consulta como {@code
 * telemetria_dlt_total}.
 *
 * <p>El lag del consumidor y la latencia HTTP no están aquí: los publican solos Spring Kafka y
 * Spring WebFlux.
 */
public final class NombresDeMetricas {

    /** Contador de mensajes enviados a {@code telemetry.dlt}. Lo incrementa P09, etapa 10. */
    public static final String TELEMETRIA_DLT = "telemetria.dlt";

    /** Contador de lecturas descartadas por duplicadas. Lo incrementa P09. */
    public static final String TELEMETRIA_DUPLICADOS = "telemetria.duplicados";

    /**
     * Temporizador de la latencia del pipeline: {@code ingested_at - ts} de cada posición
     * (G-WPT-004). Lo registra P09 al guardar.
     */
    public static final String TELEMETRIA_LATENCIA = "telemetria.latencia";

    /** Contador de alertas creadas. Lo incrementa P14; el tablero lo muestra por minuto. */
    public static final String ALERTAS_CREADAS = "alertas.creadas";

    /**
     * Gauge de filas del outbox sin publicar ({@code published_at} nulo). Lo actualiza el relé al
     * final de cada pasada; en Prometheus es {@code waypoint_outbox_pendientes}.
     */
    public static final String OUTBOX_PENDIENTES = "waypoint.outbox.pendientes";

    /**
     * Contador de lecturas recibidas por HTTP (Fase 10), con los tags {@code fuente} (osmand,
     * traccar) y {@code resultado} (aceptada, token, desconocido, sin_vehiculo, invalida,
     * limitada). En Prometheus es {@code ingesta_http_total}.
     */
    public static final String INGESTA_HTTP = "ingesta.http";

    private NombresDeMetricas() {}
}
