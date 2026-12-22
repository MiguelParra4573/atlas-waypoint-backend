package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.telemetry.application.MarcadoresDeFlota;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/fleet")
public class FleetSnapshotController {

    private final MarcadoresDeFlota marcadores;

    public FleetSnapshotController(MarcadoresDeFlota marcadores) {
        this.marcadores = marcadores;
    }

    @GetMapping("/snapshot")
    @Operation(
            summary = "Snapshot de la flota",
            description =
                    "Devuelve la última posición de cada vehículo que publicó alguna vez, con su"
                            + " placa y su estado, en un arreglo. Un vehículo que nunca publicó no"
                            + " sale. Error si la base falla.")
    @ApiResponse(responseCode = "200", description = "OK")
    @ApiResponse(responseCode = "401", description = "No autorizado: falta token")
    @ApiResponse(responseCode = "403", description = "Prohibido: falta permiso VER_OPERACION")
    public Mono<List<UltimaPosicionResponse>> snapshot() {
        return marcadores
                .marcadores()
                .map(lista -> lista.stream().map(UltimaPosicionResponse::desde).toList());
    }
}
