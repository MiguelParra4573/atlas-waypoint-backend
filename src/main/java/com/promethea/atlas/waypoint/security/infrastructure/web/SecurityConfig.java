package com.promethea.atlas.waypoint.security.infrastructure.web;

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
import org.springframework.security.config.web.server.ServerHttpSecurity;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationConverter;
import org.springframework.security.oauth2.server.resource.authentication.JwtGrantedAuthoritiesConverter;
import org.springframework.security.oauth2.server.resource.authentication.ReactiveJwtAuthenticationConverterAdapter;
import org.springframework.security.web.server.SecurityWebFilterChain;
import org.springframework.security.web.server.authorization.AuthorizationContext;
import org.springframework.security.web.server.authorization.IpAddressReactiveAuthorizationManager;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;
import org.springframework.web.cors.reactive.UrlBasedCorsConfigurationSource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@Configuration(proxyBeanMethods = false)
@EnableWebFluxSecurity
@EnableConfigurationProperties(SecurityProperties.class)
public class SecurityConfig {

    @Bean
    public SecurityWebFilterChain cadena(
            ServerHttpSecurity http,
            SecurityProblemHandler problemas,
            SecurityProperties propiedades) {
        return http.csrf(ServerHttpSecurity.CsrfSpec::disable)
                .cors(cors -> cors.configurationSource(origenes(propiedades)))
                .authorizeExchange(rutas -> reglas(rutas, propiedades))
                .exceptionHandling(
                        errores ->
                                errores.authenticationEntryPoint(problemas)
                                        .accessDeniedHandler(problemas))
                .oauth2ResourceServer(
                        servidor ->
                                servidor.authenticationEntryPoint(problemas)
                                        .accessDeniedHandler(problemas)
                                        .jwt(
                                                jwt ->
                                                        jwt.jwtAuthenticationConverter(
                                                                permisosDelToken())))
                .build();
    }

    /*
    ESQUELETO · reglas de alertas (P15)
    Hace      Agrega a reglas, antes de .anyExchange():
              1. GET "/alerts" y GET "/vehicles/{vehicleId}/alerts" con VER_OPERACION: suma las
                 dos a la lista de GET que ya pide VER_OPERACION.
              2. POST "/alerts/{id}/acknowledge" con RECONOCER_ALERTAS, en su propio pathMatchers.
    Ojo       El GET de /vehicles/{vehicleId}/alerts tiene que ir antes de "/vehicles/**", que
              pide GESTIONAR_FLOTA: la primera regla que coincide gana, y un SUPERVISOR recibiría
              403 en el histórico.
    Terminaste AuthorizationMatrixTests pasa con las tres filas nuevas. Al terminar, borra este
              comentario.
    */
    private static void reglas(
            ServerHttpSecurity.AuthorizeExchangeSpec rutas, SecurityProperties properties) {
        rutas.pathMatchers(HttpMethod.POST, "/auth/login", "/auth/refresh")
                .permitAll()
                .pathMatchers(HttpMethod.POST, "/auth/logout")
                .authenticated()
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
                .pathMatchers("/users/**", "/roles/**", "/permissions/**")
                .hasAnyAuthority(Permission.GESTIONAR_USUARIOS.name())
                .pathMatchers(
                        HttpMethod.GET,
                        "/vehicles/{id}/driver",
                        "/vehicles/{id}/deliveries",
                        "/deliveries/pending",
                        "/geofences",
                        "/locations")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .pathMatchers(HttpMethod.PUT, "/vehicles/{id}/geofences/{geofenceId}")
                .hasAnyAuthority(Permission.GESTIONAR_GEOCERCAS.name())
                .pathMatchers("/geofences/**", "/locations/**")
                .hasAnyAuthority(Permission.GESTIONAR_GEOCERCAS.name())
                .pathMatchers("/deliveries/**")
                .hasAnyAuthority(Permission.GESTIONAR_ENTREGAS.name())
                .pathMatchers("/vehicles/**", "/drivers/**")
                .hasAnyAuthority(Permission.GESTIONAR_FLOTA.name())
                .pathMatchers(HttpMethod.GET, "/fleet/snapshot")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .pathMatchers(HttpMethod.GET, "/fleet/stream")
                .hasAnyAuthority(Permission.VER_OPERACION.name())
                .anyExchange()
                .denyAll();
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
