package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.common.ratelimit.IpDelCliente;
import com.promethea.atlas.waypoint.common.ratelimit.LimitadorDeTasa;
import com.promethea.atlas.waypoint.common.ratelimit.RateLimitProperties;
import com.promethea.atlas.waypoint.security.application.RecuperacionDeAcceso;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.Locale;
import org.springframework.http.HttpStatus;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Recuperación de la contraseña por correo. Rutas públicas, con los mismos topes del login. */
@RestController
@RequestMapping("/auth/password-reset")
public class PasswordResetController {

    private final RecuperacionDeAcceso service;
    private final LimitadorDeTasa limitador;
    private final IpDelCliente ips;
    private final RateLimitProperties limites;

    public PasswordResetController(
            RecuperacionDeAcceso service,
            LimitadorDeTasa limitador,
            IpDelCliente ips,
            RateLimitProperties limites) {
        this.service = service;
        this.limitador = limitador;
        this.ips = ips;
        this.limites = limites;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            summary = "Pedir un enlace para crear otra contraseña",
            description =
                    "Responde lo mismo exista o no la cuenta. El enlace llega por correo, sirve una"
                            + " vez y anula el anterior.")
    @ApiResponse(responseCode = "202", description = "Solicitud recibida")
    @ApiResponse(responseCode = "422", description = "Falta el correo")
    @ApiResponse(
            responseCode = "429",
            description = "Demasiadas solicitudes por IP o por correo: code RATE_LIMITED")
    @ApiResponse(responseCode = "503", description = "No hay servidor de correo configurado")
    public Mono<Void> solicitar(
            @Valid @RequestBody PasswordResetRequest request, ServerHttpRequest peticion) {
        String correo = request.email().trim().toLowerCase(Locale.ROOT);
        return limitador
                .exigir("recuperar:ip:" + ips.de(peticion), limites.loginPorIp())
                .then(limitador.exigir("recuperar:correo:" + correo, limites.loginPorCorreo()))
                .then(Mono.defer(() -> service.solicitar(correo)));
    }

    @PostMapping("/confirm")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Crear la contraseña con el enlace del correo",
            description =
                    "Guarda la contraseña, cierra todas las sesiones y avisa por correo. Hay que"
                            + " iniciar sesión después.")
    @ApiResponse(responseCode = "204", description = "Contraseña guardada")
    @ApiResponse(
            responseCode = "422",
            description = "Enlace vencido o usado (campo token), o política incumplida")
    @ApiResponse(responseCode = "429", description = "Demasiados intentos: code RATE_LIMITED")
    public Mono<Void> confirmar(
            @Valid @RequestBody PasswordResetConfirmRequest request, ServerHttpRequest peticion) {
        return limitador
                .exigir("recuperar:confirmar:" + ips.de(peticion), limites.loginPorIp())
                .then(
                        Mono.defer(
                                () -> service.restablecer(request.token(), request.newPassword())));
    }
}
