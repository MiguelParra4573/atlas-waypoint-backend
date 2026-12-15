package com.promethea.atlas.waypoint.kpi.infrastructure.persistence;

import org.springframework.stereotype.Component;

/*
ESQUELETO · FlotaOperativaAdapter
Qué es     Adaptador de FlotaOperativa: el KPI 4 en una consulta sobre vehicle.
Declara    `@Component public class FlotaOperativaAdapter implements FlotaOperativa`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 utilizacion.
Terminaste FlotaOperativaAdapterTests pasa entera. Al terminar, borra este comentario.
Igual a    EntregasCerradasAdapter, en este mismo paquete.
*/
@Component
public class FlotaOperativaAdapter {

    /*
    1 · Campos y constructor
    Campos    private final DatabaseClient db;
    */

    /*
    2 · utilizacion
    Firma     @Override public Mono<UtilizacionDeFlota> utilizacion()
    Hace      1. La consulta:
                 SELECT count(*) FILTER (WHERE status = 'ACTIVE') AS en_uso,
                        count(*) FILTER (WHERE status <> 'DECOMMISSIONED') AS operativos
                 FROM vehicle
              2. La fila a new UtilizacionDeFlota(en_uso, operativos).
    Por qué   ACTIVE lo escribe P13 al poner una entrega en curso y vuelve a IDLE cuando el
              vehículo no tiene más (G-WPT-016 y G-WPT-032, decididos): se cuentan vehículos, no
              entregas. Un retirado no entra en el denominador (regla 3).
    Ojo       Mientras P13 no esté construido, ningún vehículo pasa a ACTIVE y el KPI da 0 con la
              flota trabajando.
    Igual a   VehicleRepository.countOperativos, en fleet: el mismo filtro del denominador.
    */
}
