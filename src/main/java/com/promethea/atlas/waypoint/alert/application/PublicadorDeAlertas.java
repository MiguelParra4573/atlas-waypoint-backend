package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · PublicadorDeAlertas
Qué es     Puerto de salida: avisa que se creó una alerta (etapa 7 de P14).
Lo usan    DeteccionDeAlertas, solo con alertas nuevas. Lo implementa KafkaPublicadorDeAlertas.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · publicar
Firma     Mono<Void> publicar(Alert alerta)
Devuelve  Vacío cuando Kafka confirmó el mensaje; el error tal cual si no.
*/
public interface PublicadorDeAlertas {}
