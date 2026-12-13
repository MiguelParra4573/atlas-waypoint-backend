package com.promethea.atlas.waypoint.security.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.HashSet;
import java.util.Set;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.Test;

class RoleTests {

    @Test
    void codigoEnMinusculasSeRechaza() {
        fallaPorCampo(
                () -> new Role("auditor", "Audita", Set.of(Permission.VER_OPERACION)), "code");
    }

    @Test
    void codigoConDigitosYGuionBajoSeAcepta() {
        Role rol = new Role("AUDITOR_2", "Audita", Set.of(Permission.VER_OPERACION));

        assertThat(rol.code()).isEqualTo("AUDITOR_2");
    }

    @Test
    void sinPermisosSeRechaza() {
        fallaPorCampo(() -> new Role("AUDITOR", "Audita", Set.of()), "permissions");
    }

    @Test
    void losPermisosNoSePuedenCambiarDesdeFuera() {
        Set<Permission> originales = new HashSet<>(Set.of(Permission.VER_OPERACION));
        Role rol = new Role("AUDITOR", "Audita", originales);

        originales.add(Permission.GESTIONAR_USUARIOS);

        assertThat(rol.puede(Permission.GESTIONAR_USUARIOS)).isFalse();
    }

    @Test
    void conCambiosConservaElCodigo() {
        Role original = new Role("AUDITOR", "Audita", Set.of(Permission.VER_OPERACION));

        Role cambiado = original.conCambios("Otra", Set.of(Permission.GESTIONAR_FLOTA));

        assertThat(cambiado)
                .isEqualTo(new Role("AUDITOR", "Otra", Set.of(Permission.GESTIONAR_FLOTA)));
        assertThat(original)
                .isEqualTo(new Role("AUDITOR", "Audita", Set.of(Permission.VER_OPERACION)));
    }

    @Test
    void permisoInexistenteSeRechaza() {
        fallaPorCampo(() -> Permission.desde("VOLAR"), "permissions");
        assertThat(Permission.desde("VER_OPERACION")).isEqualTo(Permission.VER_OPERACION);
    }

    private static void fallaPorCampo(ThrowingCallable accion, String campo) {
        assertThatThrownBy(accion)
                .isInstanceOfSatisfying(
                        InvalidRoleDefinitionException.class,
                        error -> assertThat(error.campo()).contains(campo));
    }
}
