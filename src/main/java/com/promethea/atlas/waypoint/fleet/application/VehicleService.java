package com.promethea.atlas.waypoint.fleet.application;

/*
CLASE       VehicleService (implementación, caso de uso, application)
PARA QUÉ    Orquesta las cinco etapas de gestión de vehículos de la ficha P01.
SE USA EN   VehicleController; VehicleServiceTests la prueba con los dos puertos simulados.
ETAPAS      Crear, Actualizar, Cambiar estado, Desactivar, Consultar

MÉTODO POR MÉTODO
  constructor
    1. Anotar la clase con @Service y recibir VehicleStore y OngoingDeliveries por constructor,
       en campos privados y finales.

  [Crear] Mono<Vehicle> crear(String plate, String type, @Nullable Integer capacityKg)
    1. Preguntar a VehicleStore.existePlaca; si responde que sí, terminar con
       Mono.error de DuplicatePlateException.
    2. Si no existe, construir el vehículo con Vehicle.nuevo: nace en IDLE sin que nadie lo pida.
    3. Guardarlo con VehicleStore.guardar y devolver lo que responde, que trae el id de la base.

  [Actualizar] Mono<Vehicle> editar(UUID id, String type, @Nullable Integer capacityKg)
    1. Buscar con VehicleStore.buscarPorId; si viene vacío, Mono.error de
       VehicleNotFoundException con switchIfEmpty.
    2. Aplicar Vehicle.editar, que conserva la placa.
    3. Guardar y devolver el vehículo actualizado.

  [Cambiar estado] Mono<Vehicle> cambiarEstado(UUID id, VehicleStatus destino)
    1. Buscar el vehículo como en editar.
    2. Rechazar con InvalidVehicleTransitionException, con el estado actual y el destino, cualquier
       destino que no sea MAINTENANCE o IDLE: el retiro tiene su propio método, y ACTIVE lo
       escribe la ficha P06 al mover la entrega.
    3. Si status.exigeSinEntregasEnTransito(destino), preguntar a
       OngoingDeliveries.tieneEntregasEnTransito; si responde que sí, Mono.error de
       VehicleInUseException.
    4. Aplicar Vehicle.cambiarEstado(destino), guardar y devolver.

  [Desactivar] Mono<Vehicle> retirar(UUID id)
    1. Buscar el vehículo como en editar.
    2. Preguntar a OngoingDeliveries; si hay entregas en tránsito, Mono.error de
       VehicleInUseException y no se toca nada.
    3. Aplicar Vehicle.retirar, guardar y devolver. Si ya estaba retirado, devolverlo igual.

  [Consultar] Mono<PagedResult<Vehicle>> listar(PageParams pagina)
    1. Pedir VehicleStore.listarOperativos(pagina) y juntarlo en una lista con collectList.
    2. Pedir VehicleStore.contarOperativos.
    3. Combinar las dos respuestas con Mono.zip en un PagedResult con la página, el tamaño y el
       total.

  Transacción
    1. Anotar con @Transactional los métodos que leen y luego escriben (editar, cambiarEstado,
       retirar), para que la lectura y la escritura vean el mismo estado.

LISTO CUANDO
  VehicleServiceTests pasa con StepVerifier en cada camino: alta en IDLE, placa duplicada,
  vehículo inexistente, transición no permitida, retiro con entregas en tránsito y listado.

PARA ENTENDER
  Patrón    Caso de uso con nombre explícito de la capa application, sobre dos puertos. Es la
            fachada de la ficha: el controlador no conoce los puertos.
  Hilos     Proyecto en Java 21 pero reactivo de punta a punta: no hay hilos virtuales ni
            spring.threads.virtual; todo corre en el event loop de Netty. Cada método arma una
            cadena de Mono y la devuelve sin suscribirse; quien se suscribe es WebFlux.
  Funciones Function en map y flatMap: map(v -> v.editar(type, capacityKg)) transforma, y
            flatMap(store::guardar) encadena otra llamada asíncrona. Supplier en
            Mono.error(() -> new VehicleNotFoundException(id)). Predicate en filter.
  Evita     block(), Thread.sleep y cualquier llamada bloqueante: una regla de ArchUnit las
            prohíbe. Evita también devolver un DTO: el servicio habla en entidades del dominio.
*/
public class VehicleService {}
