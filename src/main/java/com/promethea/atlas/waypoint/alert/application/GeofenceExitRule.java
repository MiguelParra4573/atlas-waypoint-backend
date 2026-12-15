package com.promethea.atlas.waypoint.alert.application;

import org.springframework.stereotype.Component;

/*
ESQUELETO · GeofenceExitRule
Qué es     Regla GEOFENCE_EXIT (etapa 2 de P14): el punto cae fuera de todas sus geocercas.
Declara    `@Component public class GeofenceExitRule implements AlertRule`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 tipo, 3 evaluar.
Terminaste GeofenceExitRuleTests pasa entera. Al terminar, borra este comentario.
*/
@Component
public class GeofenceExitRule {

    /*
    1 · Campos y constructor
    Campos    private final ZonasDelVehiculo zonas;
    */

    /*
    2 · tipo
    Firma     @Override public AlertType tipo()
    Hace      Devuelve AlertType.GEOFENCE_EXIT.
    */

    /*
    3 · evaluar
    Firma     @Override public Mono<Candidata> evaluar(PosicionEvaluada posicion)
    Hace      1. SituacionEnZona situacion: zonas.situacion(vehicleId, posicion.punto()).
              2. Si situacion.tieneZonas() y no situacion.dentro(), Candidata.de(vehicleId,
                 GEOFENCE_EXIT); si no, vacío.
    Operadores
      .filter(situacion -> situacion.tieneZonas() && !situacion.dentro())
          Deja vacío lo que no es una salida.
      .map(situacion -> Candidata.de(...))
    Por qué   Sin estado en Redis: es función de la posición y de los polígonos. Un vehículo sin
              geocercas, ni asignadas ni globales, no se evalúa (G-WPT-029).
    */
}
