/**
 * La frontera de autorizacion: la cadena de filtros, con una regla por ruta y por metodo, y el
 * cuerpo de los 401 y 403 que esa cadena responde.
 *
 * <p>La cadena nombra rutas de todos los modulos como texto, sin importar sus clases. Las reglas
 * preguntan por {@code Permission} y nunca por el nombre de un rol.
 *
 * <p>Fase 2: P07.
 */
package com.promethea.atlas.waypoint.security.infrastructure.web;
