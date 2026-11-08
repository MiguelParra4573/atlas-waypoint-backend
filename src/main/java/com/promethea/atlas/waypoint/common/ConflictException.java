package com.promethea.atlas.waypoint.common;

/*
CLASE       ConflictException (excepción base abstracta, common)
PARA QUÉ    Categoría de error "los datos son válidos, pero chocan con el estado actual de otro
            recurso", sin saber de HTTP.
SE USA EN   VehicleInUseException la extiende; ProblemDetailsHandler la traduce a 409.

QUIÉN LA LANZA
  Nadie directamente: es abstracta.

CUÁNDO
  Cuando la operación se podría hacer más tarde si cambia otra cosa, como retirar un vehículo
  después de reasignar sus entregas.

CÓMO SE MUESTRA
  409 con un ProblemDetail cuyo detail dice qué hay que resolver antes.

PASOS EN ORDEN
  1. Declararla public abstract y hacer que extienda RuntimeException.
  2. Escribir un constructor protegido que reciba el mensaje y lo pase a super.

LISTO CUANDO
  ProblemDetailsHandler tiene un solo método para todos los conflictos de todos los módulos.

PARA ENTENDER
  Patrón    Traducción de excepciones por categoría.
  Hilos     No aplica.
  Funciones No aplica.
  Evita     Usarla para datos inválidos: eso es BusinessRuleException, con 422.
*/
public class ConflictException {}
