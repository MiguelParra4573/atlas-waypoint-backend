package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · AlertRule
Qué es     La interfaz que implementa cada regla: una clase por regla, sin motor de reglas externo
           (regla 1 de P14).
Lo usan    DeteccionDeAlertas, que recibe todas las reglas en una List<AlertRule>: Spring inyecta
           en esa lista cada @Component que implementa la interfaz.
Concepto   Patrón estrategia. Cada regla es intercambiable detrás de la misma firma; agregar una
           sexta es escribir una clase nueva, sin tocar DeteccionDeAlertas.
Terminaste Compila con las firmas escritas. Al terminar, borra este comentario.

1 · tipo
Firma     AlertType tipo()
Devuelve  El tipo que esta regla detecta, uno de AlertType.

2 · evaluar
Firma     Mono<Candidata> evaluar(PosicionEvaluada posicion)
Devuelve  Una Candidata si la condición se cumple; vacío si no se cumple o si la regla no se
          puede evaluar, como un umbral sin decidir. Un fallo de Redis o de la base sale tal cual.
*/
public interface AlertRule {}
