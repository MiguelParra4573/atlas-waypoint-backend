/**
 * Adaptadores de entrada HTTP de fleet.
 *
 * <p><b>Va aqui:</b> los controladores ({@code *Controller}, que solo pueden vivir en un paquete
 * {@code rest}), los DTOs de entrada con Bean Validation y los de salida con su fabrica {@code
 * desde(...)}.
 *
 * <p><b>No va aqui:</b> reglas de negocio ni manejo de errores: el controlador llama al caso de uso
 * y los errores los traduce {@code common.ProblemDetailsHandler}. Un controlador nunca devuelve una
 * entidad de dominio; lo verifica ArchUnit.
 *
 * <p>Fase 1: {@code /vehicles} (P01) y conductores (P02).
 */
package com.promethea.atlas.waypoint.fleet.infrastructure.rest;
