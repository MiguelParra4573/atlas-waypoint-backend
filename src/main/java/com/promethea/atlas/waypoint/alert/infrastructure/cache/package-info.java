/**
 * Adaptadores de Redis de alert, con el cliente reactivo.
 *
 * <p><b>Va aqui:</b> el estado por vehiculo de las reglas con ventana de tiempo.
 *
 * <p><b>No va aqui:</b> reglas de negocio ni la decision de que guardar: eso lo decide el caso de
 * uso a traves de un puerto de {@code application}, que esta clase implementa.
 *
 * <p>Fase 6: alertas y KPIs (P14).
 */
package com.promethea.atlas.waypoint.alert.infrastructure.cache;
