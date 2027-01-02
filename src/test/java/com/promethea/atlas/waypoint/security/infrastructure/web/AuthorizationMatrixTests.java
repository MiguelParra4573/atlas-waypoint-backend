package com.promethea.atlas.waypoint.security.infrastructure.web;

import static com.promethea.atlas.waypoint.security.domain.Permission.CONFIRMAR_ENTREGAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_ALERTAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_ENTREGAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_FLOTA;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_GEOCERCAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_INDICADORES;
import static com.promethea.atlas.waypoint.security.domain.Permission.GESTIONAR_USUARIOS;
import static com.promethea.atlas.waypoint.security.domain.Permission.RECONOCER_ALERTAS;
import static com.promethea.atlas.waypoint.security.domain.Permission.VER_OPERACION;
import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.http.HttpMethod.DELETE;
import static org.springframework.http.HttpMethod.GET;
import static org.springframework.http.HttpMethod.PATCH;
import static org.springframework.http.HttpMethod.POST;
import static org.springframework.http.HttpMethod.PUT;

import com.promethea.atlas.waypoint.RedisDePrueba;
import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import com.promethea.atlas.waypoint.TokensDePrueba;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.EnumSet;
import java.util.Set;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.UUID;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.reactive.server.FluxExchangeResult;
import org.springframework.test.web.reactive.server.WebTestClient;
import org.springframework.web.reactive.result.method.RequestMappingInfo;
import org.springframework.web.reactive.result.method.annotation.RequestMappingHandlerMapping;

/**
 * Cada ruta de la API contra cada permiso. Los datos son inventados: lo que importa es si la
 * petición pasó la cadena de filtros, no lo que respondió el controlador.
 */
@Import({TestcontainersConfiguration.class, RedisDePrueba.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@AutoConfigureWebTestClient
class AuthorizationMatrixTests {

    /**
     * @param permiso el que abre la ruta
     * @param otro un segundo permiso que también la abre, si lo hay
     */
    record Regla(HttpMethod metodo, String ruta, Permission permiso, @Nullable Permission otro) {
        Regla(HttpMethod metodo, String ruta, Permission permiso) {
            this(metodo, ruta, permiso, null);
        }

        EnumSet<Permission> permisos() {
            return otro == null ? EnumSet.of(permiso) : EnumSet.of(permiso, otro);
        }

        @Override
        public String toString() {
            return metodo + " " + ruta;
        }
    }

    /**
     * Las rutas de autenticación no piden permiso: el login no puede pedir un token, y el perfil
     * propio es de cualquiera que tenga sesión. Las de ingesta HTTP tampoco llevan JWT: cada una se
     * autentica sola, con el token del dispositivo o con el secreto de Traccar (ver {@link
     * #laIngestaHttpNoPideJwtYSeAutenticaSola()}).
     */
    private static final Set<String> SIN_PERMISO =
            Set.of(
                    "POST /auth/login",
                    "POST /auth/refresh",
                    "POST /auth/password-reset",
                    "POST /auth/password-reset/confirm",
                    "POST /auth/logout",
                    "POST /auth/password",
                    "GET /auth/me",
                    "GET /ingesta/osmand",
                    "POST /ingesta/osmand",
                    "POST /ingesta/traccar");

    private static final String ID = "00000000-0000-0000-0000-000000000000";

    @Autowired WebTestClient client;
    @Autowired TokensDePrueba tokens;

    @Autowired
    @Qualifier("requestMappingHandlerMapping") RequestMappingHandlerMapping rutas;

    static Stream<Regla> reglas() {
        return Stream.of(
                new Regla(POST, "/vehicles", GESTIONAR_FLOTA),
                new Regla(PUT, "/vehicles/{id}", GESTIONAR_FLOTA),
                new Regla(PATCH, "/vehicles/{id}/status", GESTIONAR_FLOTA),
                new Regla(POST, "/vehicles/{id}/decommission", GESTIONAR_FLOTA),
                new Regla(GET, "/vehicles", GESTIONAR_FLOTA),
                new Regla(POST, "/drivers", GESTIONAR_FLOTA),
                new Regla(GET, "/drivers", GESTIONAR_FLOTA),
                new Regla(PUT, "/drivers/{id}", GESTIONAR_FLOTA),
                new Regla(POST, "/drivers/{id}/deactivate", GESTIONAR_FLOTA),
                new Regla(POST, "/drivers/{id}/reactivate", GESTIONAR_FLOTA),
                new Regla(PUT, "/drivers/{id}/vehicle", GESTIONAR_FLOTA),
                new Regla(POST, "/drivers/{id}/release", GESTIONAR_FLOTA),
                new Regla(GET, "/vehicles/{id}/driver", VER_OPERACION),
                new Regla(POST, "/geofences", GESTIONAR_GEOCERCAS),
                new Regla(PUT, "/geofences/{id}", GESTIONAR_GEOCERCAS),
                new Regla(POST, "/geofences/{id}/deactivate", GESTIONAR_GEOCERCAS),
                new Regla(PUT, "/vehicles/{vehicleId}/geofences/{geofenceId}", GESTIONAR_GEOCERCAS),
                new Regla(GET, "/geofences", VER_OPERACION),
                new Regla(POST, "/geofences/{id}/reactivate", GESTIONAR_GEOCERCAS),
                new Regla(GET, "/geofences/{id}/vehicles", GESTIONAR_GEOCERCAS),
                new Regla(
                        DELETE,
                        "/vehicles/{vehicleId}/geofences/{geofenceId}",
                        GESTIONAR_GEOCERCAS),
                new Regla(GET, "/kpis", VER_OPERACION),
                new Regla(GET, "/kpi-settings", VER_OPERACION),
                new Regla(PUT, "/kpi-settings", GESTIONAR_INDICADORES),
                new Regla(GET, "/places", GESTIONAR_GEOCERCAS, GESTIONAR_ENTREGAS),
                new Regla(POST, "/locations", GESTIONAR_GEOCERCAS),
                new Regla(GET, "/locations", VER_OPERACION),
                new Regla(POST, "/locations/{id}/deactivate", GESTIONAR_GEOCERCAS),
                new Regla(DELETE, "/locations/{id}", GESTIONAR_GEOCERCAS),
                new Regla(POST, "/deliveries", GESTIONAR_ENTREGAS),
                new Regla(PUT, "/deliveries/{id}/vehicle", GESTIONAR_ENTREGAS),
                new Regla(POST, "/deliveries/{id}/confirm", CONFIRMAR_ENTREGAS),
                new Regla(POST, "/deliveries/{id}/fail", CONFIRMAR_ENTREGAS),
                new Regla(GET, "/deliveries/pending", VER_OPERACION),
                new Regla(GET, "/deliveries/assignable-vehicles", GESTIONAR_ENTREGAS),
                new Regla(GET, "/deliveries", VER_OPERACION),
                new Regla(GET, "/vehicles/{vehicleId}/deliveries", VER_OPERACION),
                new Regla(GET, "/vehicles/{id}/detail", VER_OPERACION),
                new Regla(GET, "/vehicles/{id}/track", VER_OPERACION),
                new Regla(GET, "/vehicles/{id}/alerts", VER_OPERACION),
                new Regla(GET, "/vehicle-types", GESTIONAR_FLOTA, GESTIONAR_ALERTAS),
                new Regla(POST, "/vehicle-types", GESTIONAR_FLOTA),
                new Regla(PUT, "/vehicle-types/{code}", GESTIONAR_FLOTA),
                new Regla(PATCH, "/vehicle-types/{code}", GESTIONAR_FLOTA),
                new Regla(GET, "/gps-devices", GESTIONAR_FLOTA),
                new Regla(GET, "/gps-devices/connection-guide", GESTIONAR_FLOTA),
                new Regla(POST, "/gps-devices", GESTIONAR_FLOTA),
                new Regla(PUT, "/gps-devices/{id}", GESTIONAR_FLOTA),
                new Regla(PATCH, "/gps-devices/{id}", GESTIONAR_FLOTA),
                new Regla(PUT, "/gps-devices/{id}/vehicle", GESTIONAR_FLOTA),
                new Regla(POST, "/gps-devices/{id}/token", GESTIONAR_FLOTA),
                new Regla(DELETE, "/gps-devices/{id}/vehicle", GESTIONAR_FLOTA),
                new Regla(GET, "/gps-devices/{id}/connection", GESTIONAR_FLOTA),
                new Regla(GET, "/permissions", GESTIONAR_USUARIOS),
                new Regla(GET, "/roles", GESTIONAR_USUARIOS),
                new Regla(POST, "/roles", GESTIONAR_USUARIOS),
                new Regla(PUT, "/roles/{code}", GESTIONAR_USUARIOS),
                new Regla(DELETE, "/roles/{code}", GESTIONAR_USUARIOS),
                new Regla(POST, "/users", GESTIONAR_USUARIOS),
                new Regla(GET, "/users/{id}", GESTIONAR_USUARIOS),
                new Regla(PUT, "/users/{id}", GESTIONAR_USUARIOS),
                new Regla(PUT, "/users/{id}/role", GESTIONAR_USUARIOS),
                new Regla(POST, "/users/{id}/reset-password", GESTIONAR_USUARIOS),
                new Regla(GET, "/users/{id}/sessions", GESTIONAR_USUARIOS),
                new Regla(DELETE, "/users/{id}/sessions/{sessionId}", GESTIONAR_USUARIOS),
                new Regla(DELETE, "/users/{id}/sessions", GESTIONAR_USUARIOS),
                new Regla(POST, "/users/{id}/deactivate", GESTIONAR_USUARIOS),
                new Regla(POST, "/users/{id}/reactivate", GESTIONAR_USUARIOS),
                new Regla(GET, "/users", GESTIONAR_USUARIOS),
                new Regla(GET, "/audit", GESTIONAR_USUARIOS),
                new Regla(GET, "/fleet/snapshot", VER_OPERACION),
                new Regla(GET, "/fleet/stream", VER_OPERACION),
                new Regla(GET, "/fleet/pico-y-placa", VER_OPERACION),
                new Regla(GET, "/alerts", VER_OPERACION),
                new Regla(GET, "/alerts/inbox", VER_OPERACION),
                new Regla(POST, "/distribution-centers", GESTIONAR_ENTREGAS),
                new Regla(GET, "/distribution-centers", VER_OPERACION),
                new Regla(PUT, "/distribution-centers/{id}", GESTIONAR_ENTREGAS),
                new Regla(PATCH, "/distribution-centers/{id}", GESTIONAR_ENTREGAS),
                new Regla(POST, "/delivery-window-templates", GESTIONAR_ENTREGAS),
                new Regla(GET, "/delivery-window-templates", VER_OPERACION),
                new Regla(PUT, "/delivery-window-templates/{id}", GESTIONAR_ENTREGAS),
                new Regla(PATCH, "/delivery-window-templates/{id}", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/preview", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/bulk", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/{id}/route", GESTIONAR_ENTREGAS),
                new Regla(PUT, "/workdays/{id}/order", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/{id}/confirm", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/{id}/reopen", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/{id}/cancel", GESTIONAR_ENTREGAS),
                new Regla(PUT, "/workdays/{id}/vehicle", GESTIONAR_ENTREGAS),
                new Regla(POST, "/workdays/{id}/packages", GESTIONAR_ENTREGAS),
                new Regla(DELETE, "/workdays/{id}/packages/{deliveryId}", GESTIONAR_ENTREGAS),
                new Regla(GET, "/workdays", VER_OPERACION),
                new Regla(GET, "/workdays/{id}", VER_OPERACION),
                new Regla(GET, "/workday-notices/current", VER_OPERACION),
                new Regla(GET, "/work-schedules", VER_OPERACION),
                new Regla(PUT, "/work-schedules/default", GESTIONAR_ENTREGAS),
                new Regla(PUT, "/work-schedules/centers/{centerId}", GESTIONAR_ENTREGAS),
                new Regla(DELETE, "/work-schedules/centers/{centerId}", GESTIONAR_ENTREGAS),
                new Regla(GET, "/alert-rules", GESTIONAR_ALERTAS),
                new Regla(PUT, "/alert-rules/{type}", GESTIONAR_ALERTAS),
                new Regla(GET, "/alert-rules/pico-y-placa", GESTIONAR_ALERTAS),
                new Regla(PUT, "/alert-rules/pico-y-placa", GESTIONAR_ALERTAS),
                new Regla(GET, "/holidays", GESTIONAR_ALERTAS),
                new Regla(POST, "/holidays", GESTIONAR_ALERTAS),
                new Regla(POST, "/holidays/bulk", GESTIONAR_ALERTAS),
                new Regla(PUT, "/holidays/{id}", GESTIONAR_ALERTAS),
                new Regla(DELETE, "/holidays/{id}", GESTIONAR_ALERTAS),
                new Regla(POST, "/alert-rules/custom", GESTIONAR_ALERTAS),
                new Regla(PUT, "/alert-rules/custom/{id}", GESTIONAR_ALERTAS),
                new Regla(DELETE, "/alert-rules/custom/{id}", GESTIONAR_ALERTAS),
                new Regla(POST, "/alerts/{id}/acknowledge", RECONOCER_ALERTAS),
                new Regla(POST, "/alerts/acknowledge", RECONOCER_ALERTAS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reglas")
    void sinTokenDevuelve401(Regla regla) {
        assertThat(llamar(regla, null)).isEqualTo(401);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reglas")
    void sinElPermisoDevuelve403(Regla regla) {
        String token = tokens.con(EnumSet.complementOf(regla.permisos()));

        assertThat(llamar(regla, token)).isEqualTo(403);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reglas")
    void soloConElPermisoPasa(Regla regla) {
        for (Permission permiso : regla.permisos()) {
            int estado = llamar(regla, tokens.deUsuario(UUID.fromString(ID), EnumSet.of(permiso)));

            assertThat(estado).isNotIn(401, 403).isLessThan(500);
        }
    }

    /**
     * Sin JWT, la ingesta no responde con el 401 de OAuth2 (que lleva {@code WWW-Authenticate}),
     * sino con el suyo; y un JWT en {@code Authorization} no lo frena el filtro de OAuth2, porque
     * ahí viaja el token del dispositivo: llega a la ingesta, que no encuentra el dispositivo
     * (404). El endpoint de Traccar, sin secreto configurado, da 503 y no 401 ni 403.
     */
    @Test
    void laIngestaHttpNoPideJwtYSeAutenticaSola() {
        WebTestClient sinJwt =
                client.mutate()
                        .defaultHeaders(cabeceras -> cabeceras.remove(HttpHeaders.AUTHORIZATION))
                        .build();

        sinJwt.get()
                .uri("/ingesta/osmand?id=490154203237518&lat=1&lon=2")
                .exchange()
                .expectStatus()
                .isUnauthorized()
                .expectHeader()
                .doesNotExist(HttpHeaders.WWW_AUTHENTICATE);
        sinJwt.post()
                .uri("/ingesta/osmand?id=490154203237518&lat=1&lon=2")
                .headers(h -> h.setBearerAuth(tokens.conTodos()))
                .exchange()
                .expectStatus()
                .isNotFound();
        sinJwt.post()
                .uri("/ingesta/traccar")
                .contentType(MediaType.APPLICATION_JSON)
                .bodyValue("{}")
                .exchange()
                .expectStatus()
                .isEqualTo(503);
    }

    @Test
    void ningunaRutaQuedaFueraDeLaMatriz() {
        SortedSet<String> enElCodigo =
                rutas.getHandlerMethods().entrySet().stream()
                        .filter(
                                entrada ->
                                        entrada.getValue()
                                                .getBeanType()
                                                .getPackageName()
                                                .startsWith("com.promethea"))
                        .flatMap(entrada -> metodoYRuta(entrada.getKey()))
                        .collect(Collectors.toCollection(TreeSet::new));

        SortedSet<String> enLaMatriz =
                reglas().map(Regla::toString).collect(Collectors.toCollection(TreeSet::new));
        enLaMatriz.addAll(SIN_PERMISO);

        assertThat(enElCodigo).isEqualTo(enLaMatriz);
    }

    private static Stream<String> metodoYRuta(RequestMappingInfo info) {
        return info.getMethodsCondition().getMethods().stream()
                .flatMap(
                        metodo ->
                                info.getPatternsCondition().getPatterns().stream()
                                        .map(ruta -> metodo + " " + ruta.getPatternString()));
    }

    /** Devuelve el código HTTP de llamar a la ruta con ese token, o sin ninguno si es nulo. */
    private int llamar(Regla regla, @Nullable String token) {
        FluxExchangeResult<byte[]> resultado =
                client.mutate()
                        .defaultHeaders(
                                cabeceras -> {
                                    cabeceras.remove(HttpHeaders.AUTHORIZATION);
                                    if (token != null) {
                                        cabeceras.setBearerAuth(token);
                                    }
                                })
                        .build()
                        .method(regla.metodo())
                        .uri(regla.ruta().replaceAll("\\{[^}]+}", ID))
                        .contentType(MediaType.APPLICATION_JSON)
                        .bodyValue("{}")
                        .exchange()
                        .returnResult(byte[].class);
        // Sin leer el cuerpo: el de /fleet/stream no termina. Cancelarlo cierra la conexión.
        resultado.getResponseBody().subscribe().dispose();
        return resultado.getStatus().value();
    }
}
