package com.promethea.atlas.waypoint.alert.application;

import org.springframework.stereotype.Service;

/*
ESQUELETO · AlertService
Qué es     Caso de uso de P15: reconocer una alerta y consultar el panel y el histórico.
Lo usan    AlertController.
Declara    `@Service public class AlertService`
Orden      Dentro del cuerpo: 1 campos y constructor, 2 reconocer, 3 abiertas, 4 historial,
           5 resolver.
Terminaste AlertServiceTests pasa entera. Al terminar, borra este comentario.
Concepto   Reconocer no es resolver. Reconocer deja constancia de quién vio la alerta y la deja
           abierta; solo RESOLVED, que es del sistema, libera la deduplicación de P14.
*/
@Service
public class AlertService {

    /*
    1 · Campos y constructor
    Campos    AlertStore alertas y Clock reloj, `private final`. El Clock es el bean de
              common/ClockConfig.
    */

    /*
    2 · reconocer
    Firma     public Mono<Alert> reconocer(UUID id, UUID usuario)
    Devuelve  La alerta ACKNOWLEDGED. AlertNotFoundException (404) si no existe;
              AlertNotActiveException (409) si ya estaba reconocida o resuelta.
    Hace      1. OffsetDateTime momento: OffsetDateTime.now(reloj).
              2. Boolean cambio: alertas.reconocerSiActiva(id, usuario, momento).
              3. Después, en los dos casos, Alert alerta: alertas.buscar(id). Si viene vacío,
                 AlertNotFoundException.
              4. Si cambio es false, AlertNotActiveException con el estado de alerta.
              5. Si es true, devuelve alerta, ya con el usuario y la hora.
    Operadores
      .flatMap(cambio -> alertas.buscar(id).switchIfEmpty(Mono.error(() -> new ...))
              .flatMap(alerta -> cambio ? Mono.just(alerta) : Mono.error(...)))
          Lee la fila después del UPDATE: así se devuelve lo que quedó en la base.
    Por qué   No se lee antes para decidir: entre leer y escribir otro operador podría
              adelantarse. El UPDATE con WHERE status = 'ACTIVE' decide solo (camino de error 8).
    Sin decidir G-WPT-022, G-WPT-023 y G-WPT-046: el aviso del cambio a alerts.events y al stream.
    */

    /*
    3 · abiertas
    Firma     public Mono<PagedResult<Alert>> abiertas(PageParams pagina)
    Hace      Mono.zip de alertas.abiertas(pagina).collectList() y alertas.contarAbiertas(), y
              arma new PagedResult<>(lista, pagina.page(), pagina.size(), total).
    Por qué   PageParams ya recorta size a 200 (G-WPT-012, criterio 6).
    Igual a   RoleService.listar, en security.
    */

    /*
    4 · historial
    Firma     public Flux<Alert> historial(UUID vehicleId)
    Hace      Delega en alertas.historialDe(vehicleId).
    */

    /*
    5 · resolver
    Sin decidir G-WPT-037: quién detecta que la condición cesó y llama aquí. La transición ya
              existe en el dominio, Alert.resuelta(momento). No escribas este método hasta
              decidir el hueco: sin él, una alerta nunca se cierra y el siguiente episodio del
              mismo tipo y vehículo no se crea.
    */
}
