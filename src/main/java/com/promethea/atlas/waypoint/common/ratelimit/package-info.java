/**
 * Límite de tasa con contadores en Redis (G-WPT-014): ventana fija, un contador por clave. Como el
 * resto de {@code common}, no conoce a ningún módulo de negocio: cada controlador decide qué clave
 * limita y con qué tope. Si Redis falla, deja pasar y lo registra: el login no depende de Redis.
 */
package com.promethea.atlas.waypoint.common.ratelimit;
