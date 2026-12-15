package com.promethea.atlas.waypoint.telemetry.infrastructure.persistence;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · UltimasDelHistorialAdapterTests
Qué es     Prueba de integración del adaptador con Postgres real.
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste La prueba pasa. Al terminar, borra este comentario.
Igual a    PositionRepositoryTests.daLaUltimaPosicionDeCadaVehiculoParaReconstruirRedis, que
           prepara los datos igual.
*/
class UltimasDelHistorialAdapterTests {

    /*
    1 · unaPorVehiculoLaMasReciente   (etapa 3, camino 7)
    Prepara   Dos vehículos con tres posiciones cada uno, y un tercero sin ninguna.
    Comprueba Dos UltimaPosicion, cada una con el ts más nuevo de su vehículo; el tercero no sale.
    */
    @Test
    void unaPorVehiculoLaMasReciente() {}
}
