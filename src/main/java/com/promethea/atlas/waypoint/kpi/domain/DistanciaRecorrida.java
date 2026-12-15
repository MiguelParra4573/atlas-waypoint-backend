package com.promethea.atlas.waypoint.kpi.domain;

/*
ESQUELETO · DistanciaRecorrida
Qué es     KPI 2: kilómetros recorridos por la flota, sumando la distancia entre lecturas seguidas
           de cada vehículo.
Lo usan    KpiService.
Declara    `public final class DistanciaRecorrida`, con un constructor privado.
Orden      Dentro del cuerpo: 1 km.
Terminaste Cuando se decida G-WPT-042, DistanciaRecorridaTests pasa. Al terminar, borra este
           comentario.
Sin decidir G-WPT-042: la fórmula de distancia (la propuesta es haversine) y qué hacer con un salto
           de GPS (la propuesta es descartar el tramo si su velocidad implícita es imposible, con
           el número que falta en G-WPT-034). Sin esa decisión, el KPI no es implementable.
*/
public final class DistanciaRecorrida {

    /*
    1 · km
    Firma     public static double km(List<MuestraDePosicion> muestras)
    Hace      Hasta decidir G-WPT-042, devuelve 0 y deja un comentario con el ID del hueco.
              Después: agrupa por vehículo y ordena por ts como en TiempoDetenido.sumar, y suma la
              distancia de cada par seguido con la fórmula decidida.
    Igual a   Recorrido.distanciaMetros, en simulator: una fórmula de haversine ya escrita.
    */
}
