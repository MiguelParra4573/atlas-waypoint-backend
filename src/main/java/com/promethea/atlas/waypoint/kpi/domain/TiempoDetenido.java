package com.promethea.atlas.waypoint.kpi.domain;

/*
ESQUELETO · TiempoDetenido
Qué es     KPI 3: cuánto tiempo pasó la flota casi quieta, sumando los intervalos entre lecturas.
Lo usan    KpiService.
Declara    `public final class TiempoDetenido`, con un constructor privado: solo tiene un método
           estático.
Orden      Dentro del cuerpo: 1 sumar.
Terminaste TiempoDetenidoTests pasa entera. Al terminar, borra este comentario.
Concepto   Se cuenta con la telemetría y no con las alertas LONG_STOP: una parada corta no genera
           alerta, pero sí es tiempo muerto (P16, regla 2).
*/
public final class TiempoDetenido {

    /*
    1 · sumar
    Firma     public static Duration sumar(List<MuestraDePosicion> muestras)
    Devuelve  La suma de toda la flota. Duration.ZERO con menos de dos muestras.
    La idea   Si un vehículo estaba detenido en una lectura, todo el tiempo hasta su lectura
              siguiente cuenta como detenido.
    Hace      1. Map<UUID, List<MuestraDePosicion>> porVehiculo: agrupa por vehicleId.
              2. Para cada lista, ordenada por ts: recorre los pares seguidos i e i + 1; si la i
                 está detenida, suma Duration.between(ts de i, ts de i + 1).
              3. Devuelve el total.
    Pista     Collectors.groupingBy(MuestraDePosicion::vehicleId) arma el mapa. Para ordenar:
              lista.sort(Comparator.comparing(MuestraDePosicion::ts)) sobre una copia mutable.
    Ojo       Nunca sumes entre dos vehículos distintos: la última lectura de uno y la primera del
              siguiente darían un intervalo que no existe.
    */
}
