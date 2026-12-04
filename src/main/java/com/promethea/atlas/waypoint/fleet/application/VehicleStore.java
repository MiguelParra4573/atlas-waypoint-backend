package com.promethea.atlas.waypoint.fleet.application;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.UUID;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/*
CLASE       VehicleStore (interface, puerto de salida, application)
PARA QUÉ    Lo que el caso de uso necesita para guardar y leer vehículos, sin saber de R2DBC.
SE USA EN   VehicleService la usa; VehicleStoreAdapter, en infrastructure/persistence, la implementa.
ETAPAS      Crear, Actualizar, Cambiar estado, Desactivar, Consultar

FIRMAS A DECLARAR
  Mono<Vehicle> guardar(Vehicle vehiculo)
  Mono<Vehicle> buscarPorId(UUID id)
  Mono<Boolean> existePlaca(String plate)
  Flux<Vehicle> listarOperativos(PageParams pagina)
  Mono<Long>    contarOperativos()

CONTRATO
  1. guardar inserta si el id es nulo y actualiza si no; devuelve el vehículo con el id y la
     auditoría que puso la base.
  2. guardar convierte el choque contra uk_vehicle_plate en DuplicatePlateException: quien llama
     nunca ve una excepción de base de datos.
  3. buscarPorId devuelve un Mono vacío si el vehículo no existe; no lanza.
  4. listarOperativos y contarOperativos excluyen los vehículos DECOMMISSIONED, ordenan por placa y
     respetan el tope de PageParams.
  5. No hay método de borrado: retirar es un cambio de estado y la fila se conserva, porque la
     telemetría, las entregas y las alertas la referencian.

LISTO CUANDO
  VehicleService compila contra esta interfaz sin importar nada de infrastructure, y la regla de
  ArchUnit los_casos_de_uso_no_dependen_de_los_adaptadores sigue en verde.

PARA ENTENDER
  Patrón    Puerto y adaptador, con inversión de dependencias: el caso de uso define la interfaz y
            la capa de afuera la implementa. No se llama "Repository" porque ese nombre está
            reservado a infrastructure por una regla de ArchUnit.
  Hilos     Ninguno propio: devuelve Mono y Flux, y el trabajo corre en el event loop de Netty y en
            el driver R2DBC cuando alguien se suscribe.
  Funciones No aplica: es una interfaz de puerto, no funcional.
  Evita     Exponer deleteById, o devolver tipos de Spring Data como Page o Pageable.
*/
public interface VehicleStore {

    Mono<Vehicle> guardar(Vehicle vehiculo);

    Mono<Vehicle> buscarPorId(UUID id);

    Mono<Boolean> existePlaca(String plate);

    Flux<Vehicle> listarOperativos(PageParams pagina);

    Mono<Long> contarOperativos();
}
