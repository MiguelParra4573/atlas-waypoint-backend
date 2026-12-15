package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · ConsultaDePosicionesAdapterTests
Qué es     Prueba de integración del recorrido contra Postgres real, con su plan de consulta.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las tres pruebas pasan. Al terminar, borra este comentario.
Igual a    PositionRepositoryTests, en este paquete: ahí está cómo guardar un vehículo y
           posiciones.
*/
class ConsultaDePosicionesAdapterTests {

    /*
    1 · laUltimaEsLaDeTsMasReciente   (etapa 2)
    Prepara   Tres posiciones del vehículo, guardadas en desorden de ts.
    Comprueba ultima devuelve la del ts mayor; para un vehículo sin posiciones, vacío.
    */
    @Test
    void laUltimaEsLaDeTsMasReciente() {}

    /*
    2 · elRecorridoRespetaElRangoYElLimite   (etapa 4)
    Prepara   Cinco posiciones, una antes del rango y una después.
    Comprueba Solo vuelven las de adentro, ordenadas por ts; con limite 2, las dos primeras.
    */
    @Test
    void elRecorridoRespetaElRangoYElLimite() {}

    /*
    3 · elRecorridoUsaElIndice   (criterio 1)
    Ejecuta   db.sql("EXPLAIN SELECT * FROM position WHERE vehicle_id = '...' AND ts >= ...
              AND ts < ... ORDER BY ts LIMIT 2400") y junta las filas del plan en un texto.
    Comprueba El plan contiene "uk_position_vehicle_ts" y no "Seq Scan on position".
    Ojo       Con la tabla casi vacía, Postgres puede preferir leerla entera. Antes del EXPLAIN,
              corre SET enable_seqscan = off en la misma conexión, o inserta unas miles de filas.
    Sin decidir El "menos de 300 ms" del criterio no se prueba aquí: es una medida de carga, de la
              Fase 3 con volumen real.
    */
    @Test
    void elRecorridoUsaElIndice() {}
}
