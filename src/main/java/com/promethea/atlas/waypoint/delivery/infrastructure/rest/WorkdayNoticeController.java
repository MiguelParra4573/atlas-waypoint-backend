package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.AvisoDeLaTardeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

@RestController
@RequestMapping("/workday-notices")
public class WorkdayNoticeController {

    private final AvisoDeLaTardeService avisos;

    public WorkdayNoticeController(AvisoDeLaTardeService avisos) {
        this.avisos = avisos;
    }

    @GetMapping("/current")
    @Operation(
            summary = "Lo que falta planificar para el siguiente día laborable",
            description =
                    "Abierto desde la hora de salida, menos los minutos de aviso del horario, del"
                            + " último día laborable hasta la hora de entrada del siguiente, según"
                            + " el horario de cada centro activo. Los feriados no son laborables."
                            + " Fuera de hora las dos listas van vacías.")
    @ApiResponse(responseCode = "200", description = "El aviso vigente, quizá vacío")
    public Mono<WorkdayNoticeResponse> actual() {
        return avisos.actual().map(WorkdayNoticeResponse::desde);
    }
}
