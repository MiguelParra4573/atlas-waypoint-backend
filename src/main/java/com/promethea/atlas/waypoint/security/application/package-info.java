/**
 * Casos de uso y puertos de security. Paquete {@code @NullMarked}: todo es no-nulo salvo lo que se
 * marque con {@code @Nullable}, y NullAway lo verifica en cada compilacion.
 *
 * <p><b>Va aqui:</b> {@code UserService}, que orquesta el alta, el cambio de rol, la desactivacion,
 * la reactivacion y el listado de usuarios; {@code RoleService}, que administra los roles y sus
 * permisos; {@code AuthService}, que abre, renueva y cierra sesiones; y los puertos que necesita
 * del exterior: guardar usuarios y refresh tokens, calcular y comparar el hash de una contrasena, y
 * emitir un access token.
 *
 * <p><b>No va aqui:</b> BCrypt, Spring Data ni DTOs, que viven en {@code infrastructure}; ni el
 * formato del JWT ni la cadena de filtros, que tambien estan alla. Otro modulo entra a security
 * solo por este paquete. Lo verifica ArchUnit.
 *
 * <p>Fase 2: gestion de usuarios (P05), de roles y permisos (P06) y autenticacion (P07).
 */
@NullMarked
package com.promethea.atlas.waypoint.security.application;

import org.jspecify.annotations.NullMarked;
