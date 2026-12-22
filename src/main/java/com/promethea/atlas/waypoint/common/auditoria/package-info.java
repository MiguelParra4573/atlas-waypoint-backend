/**
 * Auditoría de acciones de configuración (P21). Un filtro transversal registra, tras cada escritura
 * exitosa en las rutas de administración, quién hizo qué sobre qué entidad; así los endpoints
 * nuevos quedan auditados sin tocar sus servicios. No registra cuerpos de petición.
 *
 * <p>Como el resto de {@code common}, no conoce a ningún módulo de negocio.
 *
 * <p>Fase 7: P21.
 */
@NullMarked
package com.promethea.atlas.waypoint.common.auditoria;

import org.jspecify.annotations.NullMarked;
