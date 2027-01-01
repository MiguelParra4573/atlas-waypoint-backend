package com.promethea.atlas.waypoint.kpi.infrastructure.rest;

import com.promethea.atlas.waypoint.kpi.application.ConfiguracionDeIndicadores;
import com.promethea.atlas.waypoint.kpi.domain.PanelDeIndicadores;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import reactor.core.publisher.Mono;

/** Qué indicadores muestra la torre, en qué orden y con qué meta. */
@RestController
@RequestMapping("/kpi-settings")
public class IndicadoresController {

    private final ConfiguracionDeIndicadores configuracion;

    public IndicadoresController(ConfiguracionDeIndicadores configuracion) {
        this.configuracion = configuracion;
    }

    @GetMapping
    @Operation(summary = "Configuración de los indicadores de la torre")
    @ApiResponse(responseCode = "200", description = "Todo el catálogo, en orden.")
    public Mono<IndicadoresDto> ver() {
        return configuracion.actual().map(IndicadoresDto::desde);
    }

    @PutMapping
    @Operation(
            summary = "Guardar los indicadores de la torre",
            description = "Reemplaza todo de una vez y vale para todos los usuarios.")
    @ApiResponse(responseCode = "200", description = "Guardada.")
    @ApiResponse(
            responseCode = "422",
            description =
                    "Falta o se repite un indicador, no queda ninguno visible o la meta"
                            + " está fuera de rango.")
    public Mono<IndicadoresDto> guardar(@Valid @RequestBody IndicadoresDto cuerpo) {
        return Mono.fromCallable(() -> new PanelDeIndicadores(cuerpo.aAjustes()))
                .flatMap(configuracion::guardar)
                .map(IndicadoresDto::desde);
    }
}
