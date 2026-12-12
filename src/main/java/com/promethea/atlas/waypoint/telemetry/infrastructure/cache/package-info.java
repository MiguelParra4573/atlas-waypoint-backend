/**
 * Adaptadores de Redis de telemetry, con el cliente reactivo.
 *
 * <p><b>Va aqui:</b> la ultima posicion por vehiculo en el hash {@code vehicle:{id}:last}, con un
 * TTL de 5 minutos cuya expiracion sirve para detectar la falta de senal.
 *
 * <p><b>No va aqui:</b> reglas de negocio ni la decision de que guardar: eso lo decide el caso de
 * uso a traves de un puerto de {@code application}, que esta clase implementa.
 *
 * <p>Fase 4: tiempo real y Redis (P12).
 */
package com.promethea.atlas.waypoint.telemetry.infrastructure.cache;
