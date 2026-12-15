package com.promethea.atlas.waypoint.security.infrastructure.persistence;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.DatabaseCleaner;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.r2dbc.core.DatabaseClient;
import reactor.test.StepVerifier;

/**
 * El catálogo de roles y la matriz viven en la base, sembrados por el changeSet 004. Estas pruebas
 * fijan la matriz de la Fase 2 y que la tabla {@code permission} coincide con el enum {@link
 * Permission}, que es lo único que sigue en código. {@code DatabaseCleaner} quita los roles que
 * haya creado otra clase de prueba y no toca los sembrados.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class RoleStoreAdapterTests {

    @Autowired RoleStoreAdapter roles;
    @Autowired DatabaseClient db;
    @Autowired DatabaseCleaner limpiador;

    @BeforeEach
    void limpiarBase() {
        limpiador.limpiar();
    }

    @Test
    void laTablaDePermisosCoincideConElEnum() {
        List<String> enBase =
                db.sql("SELECT code FROM permission ORDER BY code")
                        .map(fila -> String.valueOf(fila.get("code", String.class)))
                        .all()
                        .collectList()
                        .block();

        assertThat(enBase)
                .containsExactlyInAnyOrder(
                        Arrays.stream(Permission.values()).map(Enum::name).toArray(String[]::new));
    }

    @Test
    void laMatrizSembradaEsLaDeLaFase2() {
        Map<String, TreeSet<String>> matriz = new TreeMap<>();
        db.sql("SELECT role_code, permission_code FROM role_permission")
                .map(
                        fila ->
                                Map.entry(
                                        String.valueOf(fila.get("role_code", String.class)),
                                        String.valueOf(fila.get("permission_code", String.class))))
                .all()
                .doOnNext(
                        par ->
                                matriz.computeIfAbsent(par.getKey(), k -> new TreeSet<>())
                                        .add(par.getValue()))
                .blockLast();

        assertThat(matriz)
                .containsOnlyKeys("ADMIN", "DESPACHADOR", "SUPERVISOR")
                .containsEntry(
                        "ADMIN",
                        new TreeSet<>(Arrays.stream(Permission.values()).map(Enum::name).toList()))
                .containsEntry(
                        "DESPACHADOR",
                        new TreeSet<>(
                                List.of(
                                        "VER_OPERACION",
                                        "GESTIONAR_ENTREGAS",
                                        "RECONOCER_ALERTAS",
                                        "CONFIRMAR_ENTREGAS")))
                .containsEntry("SUPERVISOR", new TreeSet<>(List.of("VER_OPERACION")));
    }

    @Test
    void existeComparaElCodigoExacto() {
        StepVerifier.create(roles.existe("DESPACHADOR")).expectNext(true).verifyComplete();
        StepVerifier.create(roles.existe("CHOFER")).expectNext(false).verifyComplete();
        StepVerifier.create(roles.existe("admin")).expectNext(false).verifyComplete();
    }

    @Test
    void tienePermisoLeeLaMatriz() {
        StepVerifier.create(roles.tienePermiso("ADMIN", Permission.GESTIONAR_USUARIOS))
                .expectNext(true)
                .verifyComplete();
        StepVerifier.create(roles.tienePermiso("DESPACHADOR", Permission.GESTIONAR_USUARIOS))
                .expectNext(false)
                .verifyComplete();
        StepVerifier.create(roles.tienePermiso("CHOFER", Permission.VER_OPERACION))
                .expectNext(false)
                .verifyComplete();
    }

    @Test
    void permisosDeTraeLosDelRol() {
        StepVerifier.create(roles.permisosDe("SUPERVISOR"))
                .expectNext(Set.of(Permission.VER_OPERACION))
                .verifyComplete();
        StepVerifier.create(roles.permisosDe("CHOFER")).expectNext(Set.of()).verifyComplete();
    }
}
