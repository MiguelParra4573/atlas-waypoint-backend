package com.promethea.atlas.waypoint.common;

/*
CLASE       ProblemDetailsHandler (configuración, manejador global de errores, common)
PARA QUÉ    Convierte cada error de la API en una respuesta ProblemDetail del RFC 7807, nunca en
            una traza de pila.
SE USA EN   Spring lo aplica a todos los controladores. Lo ejercita primero VehicleController.

QUÉ DECLARAR
  1. Anotar la clase con @RestControllerAdvice y hacer que extienda ResponseEntityExceptionHandler
     de Spring WebFlux: ya traduce los errores estándar del framework a ProblemDetail, y
     spring.webflux.problemdetails.enabled=true ya está en application.properties.
  2. Un @ExceptionHandler para NotFoundException que responda 404 con ProblemDetail.forStatusAndDetail
     y el mensaje de la excepción.
  3. Un @ExceptionHandler para ConflictException que responda 409 de la misma forma.
  4. Un @ExceptionHandler para BusinessRuleException que responda 422; si excepcion.campo() trae
     un nombre, agregarlo al ProblemDetail como propiedad field. Así se nombra el campo plate de
     una placa repetida sin importar fleet desde common.
  5. Sobrescribir handleWebExchangeBindException, que es por donde llegan los errores de Bean
     Validation: cambiar el código de 400 a 422, como pide la ficha P01, y agregar una propiedad
     errors con cada campo inválido y su mensaje.

LISTO CUANDO
  Cada camino de error de la ficha P01 responde con Content-Type application/problem+json y su
  código: 422 por datos inválidos o placa repetida, 422 por transición no permitida, 409 por
  entregas en tránsito y 404 por vehículo inexistente.

PARA ENTENDER
  Patrón    Traducción de excepciones en el borde: los módulos lanzan errores de negocio y este
            único lugar decide el código HTTP. Abierto a extensión: un módulo nuevo no lo toca.
  Hilos     Cada método devuelve el ProblemDetail o un Mono de él, sin bloquear.
  Funciones Function: los errores de campo se convierten con
            getFieldErrors().stream().map(e -> ...).toList().
  Evita     Importar clases de fleet o de cualquier módulo: la regla common_no_depende_de_ningun_modulo
            de ArchUnit rompe el build. Evita también devolver el mensaje de una excepción técnica
            de la base al cliente.
*/
public class ProblemDetailsHandler {}
