package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import com.promethea.atlas.waypoint.alert.application.ReglasPropias;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Controlador REST de P18: las reglas propias por tipo de vehículo. */
@RestController
@RequestMapping("/alert-rules/custom")
public class ReglaPropiaController {

    private final ReglasPropias reglas;

    public ReglaPropiaController(ReglasPropias reglas) {
        this.reglas = reglas;
    }

    @PostMapping
    @Operation(
            summary = "Crear una regla propia",
            description =
                    "SPEEDING, LONG_STOP y NO_SIGNAL reemplazan a la de fábrica para los tipos de"
                            + " vehículo indicados. ZONE_ENTRY (con geofenceId y horario opcional)"
                            + " y OFF_HOURS (con horario) se suman: puede haber varias.")
    @ApiResponse(responseCode = "201", description = "Regla creada.")
    @ApiResponse(responseCode = "409", description = "Ya hay una para esa condición y tipo.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos.")
    public Mono<ResponseEntity<ReglaDeAlertaResponse>> crear(
            @Valid @RequestBody ReglaPropiaRequest cuerpo, @AuthenticationPrincipal Jwt jwt) {
        return reglas.crear(cuerpo.aCambio(), UUID.fromString(jwt.getSubject()))
                .map(ReglaDeAlertaResponse::desde)
                .map(
                        regla ->
                                ResponseEntity.created(
                                                URI.create("/alert-rules/custom/" + regla.id()))
                                        .body(regla));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Editar una regla propia", description = "La condición no se cambia.")
    @ApiResponse(responseCode = "200", description = "Regla guardada.")
    @ApiResponse(responseCode = "404", description = "No es una regla propia.")
    @ApiResponse(responseCode = "409", description = "Ya hay una para esa condición y tipo.")
    @ApiResponse(responseCode = "422", description = "Datos inválidos.")
    public Mono<ReglaDeAlertaResponse> editar(
            @PathVariable UUID id,
            @Valid @RequestBody ReglaPropiaRequest cuerpo,
            @AuthenticationPrincipal Jwt jwt) {
        return reglas.editar(id, cuerpo.aCambio(), UUID.fromString(jwt.getSubject()))
                .map(ReglaDeAlertaResponse::desde);
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Borrar una regla propia", description = "Vuelve a regir la de fábrica.")
    @ApiResponse(responseCode = "204", description = "Regla borrada.")
    @ApiResponse(responseCode = "404", description = "No es una regla propia.")
    public Mono<Void> borrar(@PathVariable UUID id) {
        return reglas.borrar(id);
    }
}
