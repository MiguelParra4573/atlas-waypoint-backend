package com.promethea.atlas.waypoint.delivery.application;

/*
ESQUELETO · AlertasDeEntrega
Qué es     Puerto de salida: avisa que una entrega pasó a DELAYED, para que se abra la alerta
           DELIVERY_DELAYED (P13, etapa 3).
Lo usan    CicloDeEntregaService. Lo implementa AlertasDeEntregaAdapter.
Ojo        Este módulo no crea ni deduplica la alerta: eso es P14, con el índice
           uk_alert_abierta_por_vehiculo_tipo. Acá solo se avisa.
Terminaste Compila con la firma escrita. Al terminar, borra este comentario.

1 · retrasada
Firma     Mono<Void> retrasada(Delivery entrega)
Devuelve  Vacío cuando la alerta quedó abierta, o actualizada si ya había una.
*/
public interface AlertasDeEntrega {}
