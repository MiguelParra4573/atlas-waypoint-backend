package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.ReglasDeAlerta;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Controlador REST de P18: ver y editar las reglas de alerta. */
@RestController
public class ReglaDeAlertaController {

    private final ReglasDeAlerta reglas;

    public ReglaDeAlertaController(ReglasDeAlerta reglas) {
        this.reglas = reglas;
    }

    @GetMapping("/alert-rules")
    @Operation(
            summary = "Reglas de alerta",
            description = "Las seis reglas de fábrica, en orden, y luego las propias por nombre.")
    @ApiResponse(responseCode = "200", description = "Reglas devueltas correctamente.")
    public Mono<List<ReglaDeAlertaResponse>> listar() {
        return reglas.todas().map(ReglaDeAlertaResponse::desde).collectList();
    }

    @PutMapping("/alert-rules/{type}")
    @Operation(
            summary = "Editar una regla de alerta",
            description =
                    "Guarda activación, severidad y parámetros del tipo; el detector los aplica"
                            + " sin reiniciar. PICO_Y_PLACA se edita en"
                            + " /alert-rules/pico-y-placa.")
    @ApiResponse(responseCode = "200", description = "Regla guardada.")
    @ApiResponse(responseCode = "404", description = "El tipo de alerta no existe.")
    @ApiResponse(
            responseCode = "422",
            description = "Valor fuera de rango o ajeno al tipo, o tipo PICO_Y_PLACA.")
    public Mono<ReglaDeAlertaResponse> editar(
            @PathVariable String type,
            @Valid @RequestBody ReglaDeAlertaRequest cuerpo,
            @AuthenticationPrincipal Jwt jwt) {
        UUID usuario = UUID.fromString(jwt.getSubject());
        return reglas.actualizar(type, cuerpo.aCambio(), usuario).map(ReglaDeAlertaResponse::desde);
    }
}
