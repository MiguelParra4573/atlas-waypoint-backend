package com.promethea.atlas.waypoint.delivery.infrastructure.alert;

import org.springframework.stereotype.Component;

/*
ESQUELETO · AlertasDeEntregaAdapter
Qué es     Adaptador de AlertasDeEntrega: pide al módulo alert que abra DELIVERY_DELAYED.
Declara    `@Component public class AlertasDeEntregaAdapter implements AlertasDeEntrega`
Orden      Dentro del cuerpo: 1 campo y constructor, 2 retrasada.
Terminaste Con P14 hecho, CicloDeEntregaServiceTests y la prueba de alertas de P14 pasan. Al
           terminar, borra este comentario.
Ojo        Depende de P14, que crea el caso de uso de alertas en alert/application. Hasta que
           exista, el cuerpo es un Mono.empty() con un comentario que lo diga, para que el resto
           de P13 funcione.
*/
@Component
public class AlertasDeEntregaAdapter {

    /*
    1 · Campo y constructor
    Campos    El caso de uso de alertas de P14, de alert/application. Mientras no exista, ninguno.
    */

    /*
    2 · retrasada
    Firma     @Override public Mono<Void> retrasada(Delivery entrega)
    Hace      Llama al caso de uso de P14 con el vehicleId de la entrega, el tipo
              DELIVERY_DELAYED y la hora actual. Publicar en alerts.events es de P14.
    Sin decidir G-WPT-022: alerts.events no tiene consumidor. G-WPT-046: si publicar falla
              después de guardar DELAYED.
    */
}
