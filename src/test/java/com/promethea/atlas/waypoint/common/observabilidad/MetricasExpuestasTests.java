package com.promethea.atlas.waypoint.common.observabilidad;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · MetricasExpuestasTests
Qué es     Prueba de integración de lo que raspa Prometheus (etapa 4 de P17).
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Igual a    La preparación de CorrelationIdFilterTests, sin OutputCaptureExtension.
*/
class MetricasExpuestasTests {

    /*
    1 · prometheusRespondeDesdeLaRedInterna   (etapa 4)
    Ejecuta   GET /actuator/prometheus, sin token: la prueba llama desde 127.0.0.1, que es interna.
    Comprueba 200, y el cuerpo contiene application="atlas-waypoint-backend": sin ese label los
              tableros de Grafana se ven vacíos.
    */
    @Test
    void prometheusRespondeDesdeLaRedInterna() {}

    /*
    2 · laLatenciaHttpTieneHistograma   (criterio 5)
    Prepara   Un GET /actuator/health antes, para que haya al menos una petición medida.
    Comprueba El cuerpo de /actuator/prometheus contiene "http_server_requests_seconds_bucket":
              sin buckets, Grafana no puede calcular el p95.
    */
    @Test
    void laLatenciaHttpTieneHistograma() {}
}
