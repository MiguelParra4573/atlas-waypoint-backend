/**
 * Adaptadores de salida de delivery hacia los datos de telemetría.
 *
 * <p><b>Va aqui:</b> la última posición de un vehículo, leída con SQL directo sobre la tabla {@code
 * position}. Nunca se importan clases de telemetry: el contrato es el record {@code
 * PosicionDeVehiculo} de delivery.
 *
 * <p>Fase 6: P13, la confirmación de entrega.
 */
package com.promethea.atlas.waypoint.delivery.infrastructure.telemetry;
