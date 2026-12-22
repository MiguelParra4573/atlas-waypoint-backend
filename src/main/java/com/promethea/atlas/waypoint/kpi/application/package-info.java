/**
 * El caso de uso de los KPIs y sus puertos: de dónde salen las entregas cerradas, el historial de
 * movimiento y la flota, y dónde se guarda la caché. No conoce Postgres ni Redis. Paquete
 * {@code @NullMarked}.
 *
 * <p>Este módulo no importa clases de {@code delivery}, {@code telemetry} ni {@code fleet}: lee sus
 * tablas con consultas propias, porque es un modelo de lectura que cruza los tres (V-WPT-05).
 *
 * <p>Fase 6: P16.
 */
@NullMarked
package com.promethea.atlas.waypoint.kpi.application;

import org.jspecify.annotations.NullMarked;
