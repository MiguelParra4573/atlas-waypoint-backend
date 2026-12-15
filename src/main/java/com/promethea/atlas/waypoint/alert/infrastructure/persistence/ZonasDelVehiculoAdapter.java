package com.promethea.atlas.waypoint.alert.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · ZonasDelVehiculoAdapter
Qué es     Adaptador de ZonasDelVehiculo: traduce entre alert y fleet. Un módulo entra a otro solo
           por su paquete application (ArquitecturaTests), así que llama a ZonasDeVehiculos.
Declara    `@Component public class ZonasDelVehiculoAdapter implements ZonasDelVehiculo`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 situacion.
Terminaste DeteccionDeAlertasIntegracionTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class ZonasDelVehiculoAdapter {

    /*
    1 · Campos y constructor
    Campos    private final ZonasDeVehiculos zonas;  la clase de fleet.application
    */

    /*
    2 · situacion
    Firma     @Override public Mono<SituacionEnZona> situacion(UUID vehicleId, PuntoGeo punto)
    Tipo      Método reactivo: delega y convierte.
    Hace      1. zonas.situacion(vehicleId, punto.lat(), punto.lon()).
              2. Convierte el SituacionEnZonas de fleet en el SituacionEnZona de alert, campo por
                 campo: los dos records tienen los mismos tres datos.
    Operadores
      .map(s -> new SituacionEnZona(...))
          Transforma el valor cuando llega; no hay otra operación asíncrona, por eso map y no
          flatMap.
    Por qué   Cada módulo tiene su propio record: así alert no importa nada de fleet.domain.
    */
}
