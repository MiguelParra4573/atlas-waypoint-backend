package com.promethea.atlas.waypoint.common;

/*
CLASE       BusinessRuleException (excepción base abstracta, common)
PARA QUÉ    Categoría de error "la petición viola una regla de negocio", sin saber de HTTP.
SE USA EN   DuplicatePlateException e InvalidVehicleTransitionException la extienden;
            ProblemDetailsHandler la traduce a 422.

QUIÉN LA LANZA
  Nadie directamente: es abstracta.

CUÁNDO
  Cuando la petición está bien formada pero el negocio no la acepta: una placa repetida o una
  transición de estado que la máquina no permite.

CÓMO SE MUESTRA
  422 con un ProblemDetail cuyo detail es el mensaje de la excepción.

PASOS EN ORDEN
  1. Declararla public abstract y hacer que extienda RuntimeException.
  2. Escribir un constructor protegido que reciba el mensaje y lo pase a super.
  3. Escribir public Optional<String> campo(), que devuelve Optional.empty(). Las subclases que
     apuntan a un campo concreto lo sobrescriben, como DuplicatePlateException con "plate".

LISTO CUANDO
  ProblemDetailsHandler tiene un solo método para todas las reglas violadas de todos los módulos.

PARA ENTENDER
  Patrón    Traducción de excepciones por categoría.
  Hilos     No aplica.
  Funciones No aplica.
  Evita     Crear un código de error propio en el cuerpo: el catálogo fija ProblemDetail sin campo
            codigo, y agregarlo pide una decisión escrita.
*/
public class BusinessRuleException {}
