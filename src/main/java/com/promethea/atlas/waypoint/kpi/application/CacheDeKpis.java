package com.promethea.atlas.waypoint.kpi.application;

/*
ESQUELETO · CacheDeKpis
Qué es     Puerto de salida: guarda los KPIs de un rango por un rato, para no recalcularlos en
           cada petición.
Lo usan    KpiService. Lo implementa RedisCacheDeKpis.
Terminaste Compila con las dos firmas escritas. Al terminar, borra este comentario.

1 · leer
Firma     Mono<Kpis> leer(RangoDeKpis rango)
Devuelve  Los KPIs de ese rango si siguen vigentes; vacío si nunca se guardaron o ya vencieron.

2 · guardar
Firma     Mono<Void> guardar(Kpis kpis, Duration vigencia)
Devuelve  Vacío cuando quedó guardado con esa vigencia. Si ya había, lo reemplaza.
*/
public interface CacheDeKpis {}
