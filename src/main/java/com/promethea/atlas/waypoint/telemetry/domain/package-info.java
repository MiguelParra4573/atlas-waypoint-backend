/**
 * Modelo y reglas de telemetry. Paquete {@code @NullMarked}: todo es no-nulo salvo lo que se marque
 * con {@code @Nullable}, y NullAway lo verifica en cada compilacion.
 *
 * <p>El alcance del analisis lo declara este archivo, no el {@code pom.xml}: asi no hay una lista
 * de paquetes que mantener cada vez que nace un modulo. Ver {@code convenciones.md} § Nulabilidad.
 */
@NullMarked
package com.promethea.atlas.waypoint.telemetry.domain;

import org.jspecify.annotations.NullMarked;
