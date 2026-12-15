/**
 * Adaptadores de los secretos: el hash BCrypt, el generador de contrasenas temporales y el de
 * refresh tokens con su huella SHA-256. Viven aqui y no en {@code application} porque dependen de
 * {@code spring-security-crypto} y de {@code SecureRandom}, y el caso de uso solo conoce sus
 * puertos.
 *
 * <p>Fase 2: P05 y P07.
 */
package com.promethea.atlas.waypoint.security.infrastructure.crypto;
