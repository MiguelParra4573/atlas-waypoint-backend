package com.promethea.atlas.waypoint.security.domain;

import java.util.Arrays;

/**
 * Lo que un rol puede hacer: una constante por fila de la matriz de la Fase 2 ({@code
 * docs/procesos/INDEX.md}, Modelo de autorización).
 *
 * <p>Es el único catálogo que sigue en código, porque cada permiso protege rutas que existen en el
 * código: un permiso nuevo sin código que lo use no protege nada. Debe coincidir con la tabla
 * {@code permission}; lo verifica {@code RoleStoreAdapterTests}. Qué rol tiene qué permiso vive en
 * la base ({@code role_permission}), no aquí.
 *
 * <p>Las reglas que dependen de "quién puede hacer qué" preguntan por permiso y no por nombre de
 * rol, para que un rol nuevo con el mismo permiso quede cubierto sin tocarlas (G-WPT-047).
 */
public enum Permission {
    /** Ver mapa, flota y alertas. */
    VER_OPERACION,
    /** Crear y asignar entregas. */
    GESTIONAR_ENTREGAS,
    /** Reconocer alertas. */
    RECONOCER_ALERTAS,
    /** Gestionar vehículos y conductores. */
    GESTIONAR_FLOTA,
    /** Gestionar usuarios (crear, cambiar el rol, desactivar y reactivar) y roles (P06). */
    GESTIONAR_USUARIOS,
    /** Gestionar geocercas y puntos de entrega (G-WPT-017). */
    GESTIONAR_GEOCERCAS,
    /** Confirmar una entrega como entregada (G-WPT-017); la usará P13. */
    CONFIRMAR_ENTREGAS,
    /** Editar las reglas de alerta: activación, severidad y umbrales (P18). */
    GESTIONAR_ALERTAS,
    /** Elegir los indicadores de la torre, su orden y sus metas (P16). */
    GESTIONAR_INDICADORES;

    public static Permission desde(String codigo) {
        return Arrays.stream(values())
                .filter(p -> p.name().equals(codigo))
                .findFirst()
                .orElseThrow(
                        () ->
                                new InvalidRoleDefinitionException(
                                        "permissions",
                                        String.format("No existe el permiso '%s'", codigo)));
    }
}
