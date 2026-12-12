/**
 * Adaptadores de las contrasenas: el hash BCrypt y el generador de contrasenas temporales. Viven
 * aqui y no en {@code application} porque dependen de {@code spring-security-crypto} y de {@code
 * SecureRandom}, y el caso de uso solo conoce sus puertos.
 *
 * <p>Fase 2: P05.
 */
package com.promethea.atlas.waypoint.security.infrastructure.crypto;
