package com.promethea.atlas.waypoint.security.infrastructure.web;

import com.promethea.atlas.waypoint.common.auditoria.AuditoriaFilter;
import com.promethea.atlas.waypoint.common.auditoria.RegistroDeAuditoria;
import com.promethea.atlas.waypoint.security.application.AccesoProperties;
import com.promethea.atlas.waypoint.security.application.SecurityProperties;
import com.promethea.atlas.waypoint.security.domain.Permission;
import java.util.List;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.convert.converter.Converter;
import org.springframework.http.HttpMethod;
import org.springframework.security.authentication.AbstractAuthenticationToken;
import org.springframework.security.authorization.AuthorizationDecision;
import org.springframework.security.authorization.AuthorizationResult;
import org.springframework.security.authorization.ReactiveAuthorizationManager;
import org.springframework.security.config.annotation.web.reactive.EnableWebFluxSecurity;
import org.springframework.security.config.web.server.SecurityWebFiltersOrder;
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.oauth2.server.resource.web.server.authentication.ServerBearerTokenAuthenticationConverter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authentication.ServerAuthenticationConverter;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.security.web.server.authorization.IpAddressReactiveAuthorizationManager;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
@EnableConfigurationProperties({SecurityProperties.class, AccesoProperties.class})
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain cadena(
            ServerHttpSecurity http,
            SecurityProblemHandler problemas,
            SecurityProperties propiedades,
            RegistroDeAuditoria auditoria) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(origenes(propiedades)))
                .addFilterAfter(
                        new CambioDeClaveObligatorioFilter(problemas),
                        SecurityWebFiltersOrder.AUTHENTICATION)
                .authorizeExchange(rutas -> reglas(rutas, propiedades))
                .addFilterAfter(
                        new AuditoriaFilter(auditoria), SecurityWebFiltersOrder.AUTHORIZATION)
                .exceptionHandling(
                        errores ->
                                errores.authenticationEntryPoint(problemas)
                                        .accessDeniedHandler(problemas))
                .oauth2ResourceServer(
                        servidor ->
                                servidor.authenticationEntryPoint(problemas)
                                        .accessDeniedHandler(problemas)
                                        .bearerTokenConverter(sinBearerEnIngesta())
                                        .jwt(
                                                jwt ->
                                                        jwt.jwtAuthenticationConverter(
                                                                permisosDelToken())))
                .build();
    }

    private static void reglas(
            ServerHttpSecurity.AuthorizeExchangeSpec rutas, SecurityProperties properties) {
        rutas.pathMatchers(
                        HttpMethod.POST,
                        "/auth/login",
                        "/auth/refresh",
                        "/auth/password-reset",
                        "/auth/password-reset/confirm")
                .permitAll()
                .pathMatchers(HttpMethod.POST, "/auth/logout", "/auth/password")
                .authenticated()
                .pathMatchers(HttpMethod.GET, "/auth/me")
                .authenticated()
                // Ingesta HTTP (Fase 10): sin JWT, cada ruta se autentica sola con el token del
                // dispositivo o el secreto de Traccar. No hay sesión: CSRF no aplica.
                .pathMatchers(HttpMethod.GET, "/ingesta/osmand")
                .permitAll()
                .pathMatchers(HttpMethod.POST, "/ingesta/osmand", "/ingesta/traccar")
                .permitAll()
                .pathMatchers(
                        HttpMethod.GET,
                        "/actuator/health",
                        "/actuator/health/**",
                        "/v3/api-docs",
                        "/v3/api-docs/**",
                        "/swagger-ui.html",
                        "/swagger-ui/**",
                        "/webjars/**")
                .permitAll()
                .pathMatchers("/actuator/**")
                .access(redInterna(properties.internalNetworks()))
                .pathMatchers("/users/**", "/roles/**", "/permissions/**", "/audit")
                .hasAnyAuthority(Permission.GESTIONAR_USUARIOS.name())
                .pathMatchers(
                        HttpMethod.GET,
                        "/alerts",
                        "/alerts/inbox",
                        "/vehicles/{id}/driver",
                        "/vehicles/{id}/deliveries",
                        "/vehicles/{id}/detail",
                        "/vehicles/{id}/track",
                        "/vehicles/{id}/alerts",
                        "/deliveries/pending",
                        "/deliveries",
                        "/geofences",
                        "/locations",
                        "/workdays",
                        "/workdays/{id}",
                        "/workday-notices/current",
                        "/kpis",
                        "/kpi-settings")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .pathMatchers("/kpi-settings")
                .hasAnyAuthority(Permission.GESTIONAR_INDICADORES.name())
                .pathMatchers(
                        HttpMethod.GET,
                        "/distribution-centers",
                        "/delivery-window-templates",
                        "/work-schedules")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .pathMatchers(
                        "/distribution-centers/**",
                        "/delivery-window-templates/**",
                        "/work-schedules/**")
                .hasAnyAuthority(Permission.GESTIONAR_ENTREGAS.name())
                .pathMatchers("/alert-rules", "/alert-rules/**", "/holidays", "/holidays/**")
                .hasAnyAuthority(Permission.GESTIONAR_ALERTAS.name())
                .pathMatchers(HttpMethod.POST, "/alerts/acknowledge", "/alerts/{id}/acknowledge")
                .hasAnyAuthority(Permission.RECONOCER_ALERTAS.name())
                .pathMatchers(HttpMethod.PUT, "/vehicles/{id}/geofences/{geofenceId}")
                .hasAnyAuthority(Permission.GESTIONAR_GEOCERCAS.name())
                .pathMatchers(HttpMethod.DELETE, "/vehicles/{id}/geofences/{geofenceId}")
                .hasAnyAuthority(Permission.GESTIONAR_GEOCERCAS.name())
                .pathMatchers("/geofences/**", "/locations/**")
                .hasAnyAuthority(Permission.GESTIONAR_GEOCERCAS.name())
                // Buscar un lugar es para quien crea centros, puntos o geocercas.
                .pathMatchers(HttpMethod.GET, "/places")
                .hasAnyAuthority(
                        Permission.GESTIONAR_GEOCERCAS.name(), Permission.GESTIONAR_ENTREGAS.name())
                .pathMatchers("/workdays/**")
                .hasAuthority(Permission.GESTIONAR_ENTREGAS.name())
                .pathMatchers(HttpMethod.POST, "/deliveries/{id}/confirm", "/deliveries/{id}/fail")
                .hasAuthority(Permission.CONFIRMAR_ENTREGAS.name())
                .pathMatchers("/deliveries/**")
                .hasAnyAuthority(Permission.GESTIONAR_ENTREGAS.name())
                // Leer los tipos también hace falta para crear reglas de alerta por tipo.
                .pathMatchers(HttpMethod.GET, "/vehicle-types")
                .hasAnyAuthority(
                        Permission.GESTIONAR_FLOTA.name(), Permission.GESTIONAR_ALERTAS.name())
                .pathMatchers("/vehicles/**", "/drivers/**", "/vehicle-types/**", "/gps-devices/**")
                .hasAnyAuthority(Permission.GESTIONAR_FLOTA.name())
                .pathMatchers(HttpMethod.GET, "/fleet/snapshot")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .pathMatchers(HttpMethod.GET, "/fleet/stream")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .pathMatchers(HttpMethod.GET, "/fleet/pico-y-placa")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .anyExchange()
                .denyAll();
    }

    /**
     * En {@code /ingesta/**} el {@code Authorization: Bearer} es el token del dispositivo, no un
     * JWT: sin esto el filtro de OAuth2 lo validaría como JWT y respondería 401 antes de llegar al
     * controlador.
     */
    private static ServerAuthenticationConverter sinBearerEnIngesta() {
        ServerBearerTokenAuthenticationConverter jwt =
                new ServerBearerTokenAuthenticationConverter();
        return exchange ->
                exchange.getRequest().getPath().value().startsWith("/ingesta/")
                        ? Mono.empty()
                        : jwt.convert(exchange);
    }

    private static Converter<Jwt, Mono<AbstractAuthenticationToken>> permisosDelToken() {
        var converter = new JwtGrantedAuthoritiesConverter();
        converter.setAuthoritiesClaimName("permissions");
        converter.setAuthorityPrefix("");
        var jwtConverter = new JwtAuthenticationConverter();
        jwtConverter.setJwtGrantedAuthoritiesConverter(converter);
        return new ReactiveJwtAuthenticationConverterAdapter(jwtConverter);
    }

    private static ReactiveAuthorizationManager<AuthorizationContext> redInterna(
            List<String> redes) {
        return (usuario, contexto) ->
                Flux.fromIterable(redes)
                        .map(IpAddressReactiveAuthorizationManager::hasIpAddress)
                        .concatMap(regla -> regla.authorize(usuario, contexto))
                        .any(AuthorizationResult::isGranted)
                        .map(AuthorizationDecision::new);
    }

    private static CorsConfigurationSource origenes(SecurityProperties propiedades) {
        CorsConfiguration cors = new CorsConfiguration();
        cors.setAllowedOrigins(List.of(propiedades.frontendOrigin()));
        cors.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE"));
        cors.setAllowedHeaders(List.of("Authorization", "Content-Type"));
        cors.setExposedHeaders(List.of("Location"));
        cors.setAllowCredentials(true);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", cors);
        return source;
    }
}
