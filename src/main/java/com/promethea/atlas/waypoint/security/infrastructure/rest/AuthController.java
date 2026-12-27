package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.ratelimit.IpDelCliente;
import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitProperties;
import com.promethea.atlas.waypoint.security.application.AuthService;
import com.promethea.atlas.waypoint.security.application.ProfileService;
import com.promethea.atlas.waypoint.security.application.SecurityProperties;
import com.promethea.atlas.waypoint.security.application.SessionTokens;
import com.promethea.atlas.waypoint.security.domain.InvalidSessionException;
import com.promethea.atlas.waypoint.security.domain.OrigenDeSesion;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.time.Duration;
import java.util.Locale;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/auth")
public class AuthController {

    private static final String COOKIE = "refresh_token";

    private final AuthService service;
    private final ProfileService perfiles;
    private final SecurityProperties propiedades;

    private final LimitadorDeTasa limitador;
    private final IpDelCliente ips;
    private final RateLimitProperties limites;

    public AuthController(
            AuthService service,
            ProfileService perfiles,
            SecurityProperties propiedades,
            LimitadorDeTasa limitador,
            IpDelCliente ips,
            RateLimitProperties limites) {
        this.service = service;
        this.perfiles = perfiles;
        this.propiedades = propiedades;
        this.limitador = limitador;
        this.ips = ips;
        this.limites = limites;
    }

    private ResponseCookie cookie(String valor, Duration duracion) {
        return ResponseCookie.from(COOKIE, valor)
                .httpOnly(true)
                .secure(propiedades.cookieSecure())
                .sameSite("Strict")
                .path("/auth")
                .maxAge(duracion)
                .build();
    }

    private ResponseEntity<AccessTokenResponse> conCookies(SessionTokens tokens) {
        return ResponseEntity.ok()
                .header(
                        HttpHeaders.SET_COOKIE,
                        cookie(tokens.refreshToken(), propiedades.refreshTtl()).toString())
                .body(AccessTokenResponse.desde(tokens.access()));
    }

    @PostMapping("/login")
    @Operation(
            summary = "Iniciar sesión",
            description = "Inicia sesión con correo electrónico y contraseña")
    @ApiResponse(responseCode = "200", description = "Inicio de sesión exitoso")
    @ApiResponse(
            responseCode = "401",
            description =
                    "Credenciales inválidas, o contraseña temporal vencida: code"
                            + " TEMPORARY_PASSWORD_EXPIRED")
    @ApiResponse(responseCode = "422", description = "Datos de entrada inválidos")
    @ApiResponse(
            responseCode = "429",
            description = "Demasiados intentos por IP o por correo: code RATE_LIMITED, Retry-After")
    public Mono<ResponseEntity<AccessTokenResponse>> login(
            @Valid @RequestBody LoginRequest loginRequest, ServerHttpRequest peticion) {
        String correo = loginRequest.email().trim().toLowerCase(Locale.ROOT);
        String ip = ips.de(peticion);
        OrigenDeSesion origen =
                new OrigenDeSesion(
                        IpDelCliente.DESCONOCIDA.equals(ip) ? null : ip,
                        peticion.getHeaders().getFirst(HttpHeaders.USER_AGENT));
        return limitador
                .exigir("login:ip:" + ip, limites.loginPorIp())
                .then(limitador.exigir("login:correo:" + correo, limites.loginPorCorreo()))
                .then(
                        Mono.defer(
                                () ->
                                        service.iniciarSesion(
                                                loginRequest.email(),
                                                loginRequest.password(),
                                                origen)))
                .map(this::conCookies);
    }

    @PostMapping("/refresh")
    @Operation(
            summary = "Actualizar token de acceso",
            description =
                    "Actualiza el token de acceso utilizando un token de actualización válido")
    @ApiResponse(responseCode = "200", description = "Token de acceso actualizado exitosamente")
    @ApiResponse(responseCode = "401", description = "Token de actualización inválido o expirado")
    public Mono<ResponseEntity<AccessTokenResponse>> refrescar(
            @Nullable @CookieValue(name = COOKIE, required = false) String token) {
        return Mono.justOrEmpty(token)
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .flatMap(service::refrescarSesion)
                .map(this::conCookies);
    }

    @PostMapping("/logout")
    @Operation(
            summary = "Cerrar sesión",
            description = "Cierra la sesión del usuario y elimina el token de actualización")
    @ApiResponse(
            responseCode = "200",
            description = "Sesión cerrada exitosamente, también si ya estaba cerrada")
    @ApiResponse(responseCode = "401", description = "Falta el token de acceso")
    public Mono<ResponseEntity<Void>> cerrarSesion(
            @Nullable @CookieValue(name = COOKIE, required = false) String token) {
        return Mono.justOrEmpty(token)
                .flatMap(service::cerrarSesion)
                .then(
                        Mono.fromSupplier(
                                () ->
                                        ResponseEntity.ok()
                                                .header(
                                                        HttpHeaders.SET_COOKIE,
                                                        cookie("", Duration.ZERO).toString())
                                                .build()));
    }

    @GetMapping("/me")
    @Operation(
            summary = "Perfil propio",
            description =
                    "Datos y rol del dueño del token, leídos de la base. No pide ningún"
                            + " permiso y no admite consultar a otro usuario.")
    @ApiResponse(responseCode = "200", description = "Perfil devuelto correctamente")
    @ApiResponse(
            responseCode = "401",
            description = "Falta el token de acceso, o el usuario ya no existe o está inactivo")
    @ApiResponse(responseCode = "403", description = "Debe cambiar la contraseña primero")
    public Mono<MeResponse> perfil(@AuthenticationPrincipal Jwt jwt) {
        return Mono.justOrEmpty(jwt.getSubject())
                .switchIfEmpty(Mono.error(InvalidSessionException::new))
                .flatMap(sujeto -> perfiles.perfilDe(UUID.fromString(sujeto)))
                .map(MeResponse::desde);
    }

    @PostMapping("/password")
    @Operation(
            summary = "Cambiar la contraseña propia",
            description =
                    "Valida la contraseña actual, aplica la política (12 o más caracteres con"
                            + " mayúscula, minúscula y dígito), baja la marca de cambio obligatorio"
                            + " y revoca los refresh tokens: hay que iniciar sesión de nuevo.")
    @ApiResponse(responseCode = "204", description = "Contraseña cambiada")
    @ApiResponse(
            responseCode = "401",
            description =
                    "Falta el token de acceso, o la contraseña temporal venció: code"
                            + " TEMPORARY_PASSWORD_EXPIRED")
    @ApiResponse(
            responseCode = "422",
            description = "Actual incorrecta, política incumplida o igual a la actual")
    @ApiResponse(
            responseCode = "429",
            description = "Demasiados intentos del mismo usuario: code RATE_LIMITED, Retry-After")
    public Mono<ResponseEntity<Void>> cambiarContrasena(
            @AuthenticationPrincipal Jwt jwt, @Valid @RequestBody PasswordChangeRequest request) {
        UUID usuario = UUID.fromString(Objects.requireNonNull(jwt.getSubject()));
        return limitador
                .exigir("password:usuario:" + usuario, limites.cambioDeContrasenaPorUsuario())
                .then(
                        Mono.defer(
                                () ->
                                        service.cambiarContrasena(
                                                usuario,
                                                request.currentPassword(),
                                                request.newPassword())))
                .then(
                        Mono.fromSupplier(
                                () ->
                                        ResponseEntity.noContent()
                                                .header(
                                                        HttpHeaders.SET_COOKIE,
                                                        cookie("", Duration.ZERO).toString())
                                                .build()));
    }
}
