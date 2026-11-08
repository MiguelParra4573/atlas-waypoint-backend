package com.promethea.atlas.waypoint.common;

/*
CLASE       NotFoundException (excepción base abstracta, common)
PARA QUÉ    Categoría de error "el recurso pedido no existe", sin saber de HTTP.
SE USA EN   VehicleNotFoundException la extiende; ProblemDetailsHandler la traduce a 404.

QUIÉN LA LANZA
  Nadie directamente: es abstracta. La lanzan sus subclases de cada módulo.

CUÁNDO
  Cuando un caso de uso busca por id y no encuentra nada.

CÓMO SE MUESTRA
  404 con un ProblemDetail cuyo detail es el mensaje de la excepción.

PASOS EN ORDEN
  1. Declararla public abstract y hacer que extienda RuntimeException.
  2. Escribir un constructor protegido que reciba el mensaje y lo pase a super.

LISTO CUANDO
  ProblemDetailsHandler tiene un solo método para todos los "no existe" de todos los módulos.

PARA ENTENDER
  Patrón    Traducción de excepciones por categoría. Abierto a extensión y cerrado a
            modificación: un módulo nuevo agrega su subclase sin tocar el manejador.
  Hilos     No aplica.
  Funciones No aplica.
  Evita     Importar Spring aquí: el dominio extiende esta clase y no puede depender de Spring.
*/
public class NotFoundException {}
