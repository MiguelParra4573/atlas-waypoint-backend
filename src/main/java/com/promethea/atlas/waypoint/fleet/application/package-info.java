/**
 * Casos de uso y puertos de fleet. Paquete {@code @NullMarked}: todo es no-nulo salvo lo que se
 * marque con {@code @Nullable}, y NullAway lo verifica en cada compilacion.
 *
 * <p>Este paquete importa {@code fleet.domain} y define sus propios puertos como interfaces; nunca
 * importa {@code infrastructure}. Ver {@code ../docs/arquitectura.md} § Reglas de dependencia.
 */
@NullMarked
package com.promethea.atlas.waypoint.fleet.application;

import org.jspecify.annotations.NullMarked;
