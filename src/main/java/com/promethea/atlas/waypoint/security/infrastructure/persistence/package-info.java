/**
 * Adaptadores de salida a Postgres de security: el repositorio de Spring Data sobre {@code
 * app_user} y el adaptador que implementa {@code UserStore} y traduce la violacion de {@code
 * uk_app_user_email} a una excepcion de dominio; los de roles y permisos; y el de refresh tokens.
 *
 * <p>Fase 2: P05, P06 y P07.
 */
package com.promethea.atlas.waypoint.security.infrastructure.persistence;
