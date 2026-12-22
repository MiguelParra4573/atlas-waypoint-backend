/**
 * Observabilidad transversal (P17): el {@code correlationId} de cada petición y los nombres de las
 * métricas del pipeline que vigila el tablero de Grafana. No tiene agregado propio ni escribe
 * ninguna tabla de negocio: los contadores los escriben la ingesta (P09) y la detección de alertas
 * (P14) con los nombres de {@link NombresDeMetricas}.
 *
 * <p>Como el resto de {@code common}, no conoce a ningún módulo. Lo verifica ArchUnit.
 *
 * <p>Fase 7: P17.
 */
@NullMarked
package com.promethea.atlas.waypoint.common.observabilidad;

import org.jspecify.annotations.NullMarked;
