package com.promethea.atlas.waypoint.security.infrastructure.rest;

import com.promethea.atlas.waypoint.security.application.UserSessionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/users/{id}/sessions")
public class UserSessionController {

    private final UserSessionService service;

    public UserSessionController(UserSessionService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(
            summary = "Sesiones abiertas de un usuario",
            description =
                    "Las que todavía se pueden renovar, la de actividad más reciente primero. La IP"
                            + " y el navegador faltan en las sesiones antiguas.")
    @ApiResponse(responseCode = "200", description = "Sesiones devueltas correctamente")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    public Flux<SessionResponse> listar(@PathVariable UUID id) {
        return service.listar(id).map(SessionResponse::desde);
    }

    @DeleteMapping("/{sessionId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Cierra una sesión de un usuario",
            description = "El acceso ya emitido sigue sirviendo hasta que vence, 15 minutos.")
    @ApiResponse(responseCode = "204", description = "Sesión cerrada")
    @ApiResponse(responseCode = "404", description = "No es una sesión abierta de ese usuario")
    public Mono<Void> cerrar(@PathVariable UUID id, @PathVariable UUID sessionId) {
        return service.cerrar(id, sessionId);
    }

    @DeleteMapping
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Cierra todas las sesiones de un usuario",
            description = "También responde 204 si no tenía ninguna.")
    @ApiResponse(responseCode = "204", description = "Sesiones cerradas")
    @ApiResponse(responseCode = "404", description = "Usuario no encontrado")
    public Mono<Void> cerrarTodas(@PathVariable UUID id) {
        return service.cerrarTodas(id);
    }
}
