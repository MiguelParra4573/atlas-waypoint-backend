package com.promethea.atlas.waypoint.alert.application;

/*
ESQUELETO · AlertStore
Qué es     Puerto de salida de P15: lo que el caso de uso necesita de la tabla alert.
Lo usan    AlertService. Lo implementa AlertStoreAdapter.
Concepto   Puerto. Una interfaz que dice qué necesita el caso de uso, sin decir que detrás hay
           Postgres. Igual que UserStore en security.
Ojo        Sin tipos de Spring Data: nada de Pageable ni de AlertRepository en las firmas.
Terminaste Compila con las cinco firmas. Al terminar, borra este comentario.

1 · buscar
Firma     Mono<Alert> buscar(UUID id)
Devuelve  La alerta, o vacío si no existe.

2 · reconocerSiActiva
Firma     Mono<Boolean> reconocerSiActiva(UUID id, UUID usuario, OffsetDateTime momento)
Devuelve  true si la alerta estaba ACTIVE y quedó ACKNOWLEDGED; false si no estaba ACTIVE (o no
          existe). Lo decide la base en un solo UPDATE: así dos operadores a la vez no se pisan.

3 · abiertas
Firma     Flux<Alert> abiertas(PageParams pagina)
Devuelve  Las no RESOLVED, por triggered_at descendente, una página.

4 · contarAbiertas
Firma     Mono<Long> contarAbiertas()

5 · historialDe
Firma     Flux<Alert> historialDe(UUID vehicleId)
Devuelve  Todas las del vehículo, abiertas y cerradas, por triggered_at descendente.
*/
public interface AlertStore {}
