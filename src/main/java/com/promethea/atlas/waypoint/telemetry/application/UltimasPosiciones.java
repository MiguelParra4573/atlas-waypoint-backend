package com.promethea.atlas.waypoint.telemetry.application;

/*
ESQUELETO · UltimasPosiciones
Qué es     Puerto de salida: la última posición de cada vehículo en el almacén rápido (Redis).
           Lo leen el snapshot (P10) y, cuando se decida G-WPT-019, lo escribe la ingesta (P09,
           etapa 5): por eso la forma de la clave vive en un solo adaptador.
Lo usan    SnapshotDeFlota. Lo implementa UltimasPosicionesRedis.
Terminaste Compila con las dos firmas escritas. Al terminar, borra este comentario.

1 · todas
Firma     Flux<UltimaPosicion> todas()
Devuelve  Una por vehículo con señal vigente, sin orden. Un vehículo cuya clave expiró no sale:
          eso significa que lleva más de 5 minutos sin publicar. Vacío si no hay ninguna.

2 · guardarTodas
Firma     Mono<Void> guardarTodas(List<UltimaPosicion> posiciones)
Devuelve  Termina cuando todas quedaron escritas, cada una con el TTL de la ingesta. Error si
          Redis falla.
*/
public interface UltimasPosiciones {}
