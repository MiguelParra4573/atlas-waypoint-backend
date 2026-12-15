package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · AlertStoreAdapter
Qué es     Adaptador de AlertStore sobre AlertRepository, que ya existe.
Declara    `@Component public class AlertStoreAdapter implements AlertStore`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 buscarAbierta, 3 guardar.
Terminaste DeteccionDeAlertasIntegracionTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class AlertStoreAdapter {

    /*
    1 · Campos y constructor
    Campos    private final AlertRepository repositorio;
    */

    /*
    2 · buscarAbierta
    Firma     @Override public Mono<Alert> buscarAbierta(UUID vehicleId, AlertType type)
    Hace      Delega en repositorio.findAbierta(vehicleId, type).
    */

    /*
    3 · guardar
    Firma     @Override public Mono<Alert> guardar(Alert alerta)
    Hace      Delega en repositorio.save(alerta).
    Ojo       La DuplicateKeyException del índice único sale tal cual: el caso de uso la atrapa.
    */
}
