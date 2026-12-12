/**
 * Adaptadores de salida de delivery hacia el módulo fleet.
 *
 * <p><b>Va aqui:</b> la implementacion de los puertos de delivery que se resuelven preguntando a
 * fleet, siempre por su paquete {@code application}. Nunca se importa el dominio de fleet; lo
 * verifica ArchUnit.
 *
 * <p>Fase 1: P04, la asignacion de vehiculo.
 */
package com.promethea.atlas.waypoint.delivery.infrastructure.fleet;
