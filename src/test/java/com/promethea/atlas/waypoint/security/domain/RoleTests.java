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
                () -> new Role("auditor", "Auditor", "Audita", Set.of(Permission.VER_OPERACION)),
                "code");
    }

    @Test
    void codigoConDigitosYGuionBajoSeAcepta() {
        Role rol = new Role("AUDITOR_2", "Auditor", "Audita", Set.of(Permission.VER_OPERACION));

        assertThat(rol.code()).isEqualTo("AUDITOR_2");
    }

    @Test
    void sinPermisosSeRechaza() {
        fallaPorCampo(() -> new Role("AUDITOR", "Auditor", "Audita", Set.of()), "permissions");
    }

    @Test
    void losPermisosNoSePuedenCambiarDesdeFuera() {
        Set<Permission> originales = new HashSet<>(Set.of(Permission.VER_OPERACION));
        Role rol = new Role("AUDITOR", "Auditor", "Audita", originales);

        originales.add(Permission.GESTIONAR_USUARIOS);

        assertThat(rol.puede(Permission.GESTIONAR_USUARIOS)).isFalse();
    }

    @Test
    void conCambiosConservaElCodigo() {
        Role original = new Role("AUDITOR", "Auditor", "Audita", Set.of(Permission.VER_OPERACION));

        Role cambiado = original.conCambios("Revisor", "Otra", Set.of(Permission.GESTIONAR_FLOTA));

        assertThat(cambiado)
                .isEqualTo(
                        new Role("AUDITOR", "Revisor", "Otra", Set.of(Permission.GESTIONAR_FLOTA)));
        assertThat(original)
                .isEqualTo(
                        new Role("AUDITOR", "Auditor", "Audita", Set.of(Permission.VER_OPERACION)));
    }

    @Test
    void elNombreSeRecortaYAdmiteSesentaCaracteres() {
        Role rol = new Role("AUDITOR", "  Auditor  ", "Audita", Set.of(Permission.VER_OPERACION));

        assertThat(rol.name()).isEqualTo("Auditor");
        assertThat(conNombre("a".repeat(60)).name()).hasSize(60);
    }

    @Test
    void elNombreVacioSinLetrasODemasiadoLargoSeRechaza() {
        fallaPorCampo(() -> conNombre(""), "name");
        fallaPorCampo(() -> conNombre("   "), "name");
        fallaPorCampo(() -> conNombre("123 - 4"), "name");
        fallaPorCampo(() -> conNombre("a".repeat(61)), "name");
    }

    @Test
    void permisoInexistenteSeRechaza() {
        fallaPorCampo(() -> Permission.desde("VOLAR"), "permissions");
        assertThat(Permission.desde("VER_OPERACION")).isEqualTo(Permission.VER_OPERACION);
    }

    private static Role conNombre(String nombre) {
        return new Role("AUDITOR", nombre, "Audita", Set.of(Permission.VER_OPERACION));
    }

    private static void fallaPorCampo(ThrowingCallable accion, String campo) {
        assertThatThrownBy(accion)
                .isInstanceOfSatisfying(
                        InvalidRoleDefinitionException.class,
                        error -> assertThat(error.campo()).contains(campo));
    }
}
