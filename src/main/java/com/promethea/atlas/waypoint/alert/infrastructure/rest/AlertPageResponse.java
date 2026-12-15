package com.promethea.atlas.waypoint.alert.infrastructure.rest;

import java.util.List;

/** Una página del panel de alertas. */
public record AlertPageResponse(List<AlertResponse> items, int page, int size, long total) {

    /*
    ESQUELETO · AlertPageResponse
    Ya está    Los componentes.
    Orden      1 desde.
    Terminaste Compila. Al terminar, borra este comentario.

    1 · desde
    Firma     public static AlertPageResponse desde(PagedResult<Alert> resultado)
    Igual a   RolePageResponse.desde, en security: es el mismo método con otro tipo.
    */
}
