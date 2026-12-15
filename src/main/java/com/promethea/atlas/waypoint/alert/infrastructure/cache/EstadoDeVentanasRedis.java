package com.promethea.atlas.waypoint.alert.infrastructure.cache;

import org.springframework.stereotype.Component;

/*
ESQUELETO · EstadoDeVentanasRedis
Qué es     Adaptador de EstadoDeVentanas sobre Redis: el contador de SPEEDING y la marca de inicio
           de LONG_STOP viven aquí y no en memoria, así un reinicio del servicio no los pierde.
Declara    `@Component public class EstadoDeVentanasRedis implements EstadoDeVentanas`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 sumarExceso, 3 inicioDeParada, 4 reiniciar.
Terminaste EstadoDeVentanasRedisTests pasa entera. Al terminar, borra este comentario.
Antes      Agrega `spring-boot-starter-data-redis-reactive` al pom. Todavía no está: el cliente de
           Redis llega con la Fase 4.
Concepto   Clave de Redis. Redis es un diccionario en memoria: guardas un valor bajo un texto, la
           clave. Aquí la clave es "alert:speeding:" más el id del vehículo, o "alert:stop:" más
           el id. Una clave por vehículo y por tipo.
*/
@Component
public class EstadoDeVentanasRedis {

    /*
    1 · Campos y constructor
    Campos    private final ReactiveStringRedisTemplate redis;  lo crea Spring Boot con el
              starter de Redis.
    */

    /*
    2 · sumarExceso
    Firma     @Override public Mono<Long> sumarExceso(UUID vehicleId)
    Tipo      Método reactivo: devuelve un Mono que habla con Redis cuando alguien se suscribe.
    Hace      1. String clave: "alert:speeding:" + vehicleId.
              2. Suma uno a esa clave y devuelve el total.
    Operadores
      redis.opsForValue().increment(clave)
          Mono<Long>. INCR de Redis es atómico: dos lecturas a la vez no pisan la cuenta. Si la
          clave no existe la crea en 0 y sube a 1.
    Sin decidir G-WPT-046: si Redis no responde, el error sale tal cual y la regla no cuenta.
              Cuánto tiempo vive la clave sin lecturas tampoco está decidido.
    */

    /*
    3 · inicioDeParada
    Firma     @Override public Mono<OffsetDateTime> inicioDeParada(UUID vehicleId, OffsetDateTime ahora)
    Tipo      Método reactivo.
    Hace      1. String clave: "alert:stop:" + vehicleId.
              2. Intenta guardar ahora (en texto) solo si la clave no existe.
              3. Lee la clave y la convierte de texto a OffsetDateTime.
    Operadores
      redis.opsForValue().setIfAbsent(clave, ahora.toString())
          Mono<Boolean>: true si guardó, false si ya había una marca. No pisa la anterior.
      .then(redis.opsForValue().get(clave))
          Espera al paso 2 y lee la marca que quedó, sea la nueva o la vieja.
      .map(OffsetDateTime::parse)
    Devuelve  La hora desde la que está detenido.
    */

    /*
    4 · reiniciar
    Firma     @Override public Mono<Void> reiniciar(UUID vehicleId, AlertType type)
    Tipo      Método reactivo.
    Hace      1. Elige la clave por tipo: SPEEDING usa "alert:speeding:", LONG_STOP usa
                 "alert:stop:". Otro tipo no tiene ventana: no borra nada.
              2. Borra la clave.
    Operadores
      redis.delete(clave).then()
          delete devuelve Mono<Long> con cuántas claves borró; then() lo deja en vacío.
    */
}
