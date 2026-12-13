/**
 * Adaptadores de entrada HTTP de security.
 *
 * <p><b>Va aqui:</b> {@code UserController}, {@code RoleController} y sus DTOs. Ningun DTO de
 * respuesta lleva el hash de la contrasena; la contrasena temporal en claro sale una sola vez, en
 * la respuesta que la genera.
 *
 * <p><b>No va aqui:</b> reglas de negocio ni manejo de errores: el controlador llama al caso de uso
 * y los errores los traduce {@code common.ProblemDetailsHandler}. Un controlador nunca devuelve una
 * entidad de dominio; lo verifica ArchUnit.
 *
 * <p>Fase 2: P05 y P06. Las reglas de autorizacion de estas rutas las pone la cadena de filtros de
 * P07.
 */
package com.promethea.atlas.waypoint.security.infrastructure.rest;
