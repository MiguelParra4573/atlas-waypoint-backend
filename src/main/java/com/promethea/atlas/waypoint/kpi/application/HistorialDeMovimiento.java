package com.promethea.atlas.waypoint.kpi.application;

/*
ESQUELETO · HistorialDeMovimiento
Qué es     Puerto de salida: las posiciones de toda la flota en un rango, insumo de los KPIs 2 y 3.
Lo usan    KpiService. Lo implementa HistorialDeMovimientoAdapter.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.
Ojo        Con un rango largo puede ser mucho: 200 vehículos a una lectura cada 3 s son unos 5,7
           millones de filas por día. Mientras G-WPT-043 no ponga un tope de rango y G-WPT-008 no
           decida la retención, el costo de esta lectura no está acotado.

1 · muestras
Firma     Flux<MuestraDePosicion> muestras(RangoDeKpis rango)
Devuelve  Ordenadas por vehículo y, dentro de cada uno, por ts. Vacío si no hay telemetría.
*/
public interface HistorialDeMovimiento {}
