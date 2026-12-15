package com.promethea.atlas.waypoint.alert.infrastructure.messaging;

import org.springframework.stereotype.Component;

/*
ESQUELETO · KafkaPublicadorDeAlertas
Qué es     Adaptador de PublicadorDeAlertas: manda cada alerta nueva al topic alerts.events
           (etapa 7 de P14).
Declara    `@Component public class KafkaPublicadorDeAlertas implements PublicadorDeAlertas`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 publicar.
Terminaste KafkaPublicadorDeAlertasTests pasa entera. Al terminar, borra este comentario.
Contrato   El mensaje es el JSON de contracts/events/alert/alerts.events.v1.json: schemaVersion,
           alertId, vehicleId, type, severity, triggeredAt y deliveryId (nulo si no es
           DELIVERY_DELAYED).
*/
@Component
public class KafkaPublicadorDeAlertas {

    /*
    1 · Campos y constructor
    Campos    private final KafkaTemplate<String, String> kafka, ObjectMapper json (o JsonMapper,
              según lo que declare Spring Boot 4) y AlertasProperties propiedades.
    */

    /*
    2 · publicar
    Firma     @Override public Mono<Void> publicar(Alert alerta)
    Tipo      Método reactivo que envuelve una llamada con futuro: KafkaTemplate no es reactivo.
    Hace      1. String cuerpo: el JSON del contrato, con schemaVersion en 1.
              2. kafka.send(propiedades.topic(), alerta.vehicleId().toString(), cuerpo).
              3. Convierte el futuro en Mono y descarta el resultado.
    Operadores
      Mono.fromFuture(() -> kafka.send(...))
          Mono.fromFuture espera un CompletableFuture. Con el supplier el envío se hace al
          suscribirse y no antes.
      .then()
          Vacío cuando Kafka confirmó; el error tal cual si falló.
    Ojo       La clave es el vehicleId: conserva el orden de los mensajes por vehículo.
    Sin decidir G-WPT-046: si el envío falla, la alerta ya está guardada y no se vuelve a publicar.
              G-WPT-022: hoy ningún proceso lee este topic.
    */
}
