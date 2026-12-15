/**
 * Firma y validacion de los access tokens: los beans que conocen el secreto y el adaptador que
 * implementa {@code TokenIssuer}. Es el unico paquete que sabe que el access token es un JWT; el
 * caso de uso solo conoce el puerto.
 *
 * <p>Fase 2: P07.
 */
package com.promethea.atlas.waypoint.security.infrastructure.jwt;
