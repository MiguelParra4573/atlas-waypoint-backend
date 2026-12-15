package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · AlertStoreAdapter
Qué es     Adaptador de AlertStore sobre AlertRepository.
Declara    `@Component public class AlertStoreAdapter implements AlertStore`
Orden      Dentro del cuerpo: 1 campo y constructor, 2 los cinco métodos.
Terminaste AlertStoreAdapterTests pasa entera. Al terminar, borra este comentario.
Igual a    UserStoreAdapter, en security.
*/
@Component
public class AlertStoreAdapter {

    /*
    1 · Campo y constructor
    Campos    private final AlertRepository repositorio;
    */

    /*
    2 · Los cinco métodos
    Hace      buscar: repositorio.findById(id).
              reconocerSiActiva: repositorio.reconocerSiActiva(id, usuario, momento) y
                 .map(filas -> filas == 1).
              abiertas: repositorio.findAbiertas(pagina.size(), pagina.desplazamiento()).
              contarAbiertas: repositorio.contarAbiertas().
              historialDe: repositorio.findByVehicleIdOrderByTriggeredAtDesc(vehicleId).
    Igual a   RefreshTokenStoreAdapter.marcarUsado, que convierte filas afectadas en boolean.
    */
}
