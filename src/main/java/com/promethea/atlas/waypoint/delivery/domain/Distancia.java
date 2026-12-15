package com.promethea.atlas.waypoint.delivery.domain;

/*
ESQUELETO · Distancia
Qué es     Utilidad del dominio: la distancia en metros entre dos puntos de la Tierra. La usan la
           salida del origen y la llegada al destino de P13.
Lo usan    Location.contiene.
Declara    `public final class Distancia` con un constructor privado: no se instancia.
Orden      Dentro del cuerpo: 1 metros.
Terminaste DistanciaTests pasa entera. Al terminar, borra este comentario.
Igual a    Recorrido.distanciaMetros, en backend/simulator: es la misma fórmula.
*/
public final class Distancia {

    /*
    1 · metros
    Firma     public static double metros(double latA, double lonA, double latB, double lonB)
    La idea   Fórmula de haversine: la distancia sobre la superficie de la Tierra.
    Hace      1. double dLat y dLon: las diferencias en radianes, con Math.toRadians.
              2. double h: Math.pow(Math.sin(dLat / 2), 2) + Math.cos(latA en radianes)
                 * Math.cos(latB en radianes) * Math.pow(Math.sin(dLon / 2), 2).
              3. Devuelve 2 * 6_371_000 * Math.asin(Math.sqrt(h)). 6 371 000 es el radio de la
                 Tierra en metros.
    */
}
