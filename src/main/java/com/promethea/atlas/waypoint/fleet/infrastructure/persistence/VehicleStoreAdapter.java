package com.promethea.atlas.waypoint.fleet.infrastructure.persistence;

import com.promethea.atlas.waypoint.common.PageParams;
import com.promethea.atlas.waypoint.fleet.application.VehicleStore;
import com.promethea.atlas.waypoint.fleet.domain.DuplicatePlateException;
import com.promethea.atlas.waypoint.fleet.domain.Vehicle;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Component;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/*
CLASE       VehicleStoreAdapter (implementación, adaptador de persistencia, infrastructure)
PARA QUÉ    Implementa el puerto VehicleStore con el VehicleRepository de Spring Data R2DBC.
SE USA EN   Spring lo inyecta en VehicleService a través de la interfaz VehicleStore.
ETAPAS      Crear, Actualizar, Cambiar estado, Desactivar, Consultar

MÉTODO POR MÉTODO
  constructor
    1. Anotar con @Component, declarar implements VehicleStore y recibir VehicleRepository por
       constructor.

  guardar(Vehicle vehiculo)
    1. Convertir el vehículo en fila con VehicleMapper.aFila.
    2. Llamar a repository.save con esa fila.
    3. Convertir DuplicateKeyException, que llega cuando el INSERT choca con uk_vehicle_plate, en
       DuplicatePlateException con onErrorMap.
    4. Convertir la fila guardada, que ya trae el id y la auditoría, con map(VehicleMapper::aDominio).

  buscarPorId(UUID id)
    1. Delegar en repository.findById, que ya devuelve vacío si no existe, y convertir con
       map(VehicleMapper::aDominio).

  existePlaca(String plate)
    1. Delegar en repository.existsByPlate.

  listarOperativos(PageParams pagina)
    1. Delegar en repository.findOperativos(pagina.size(), pagina.desplazamiento()). El tope de
       200 ya lo aplicó PageParams al construirse.
    2. Convertir cada fila con map(VehicleMapper::aDominio).

  contarOperativos()
    1. Delegar en repository.countOperativos.

LISTO CUANDO
  Las pruebas de VehicleControllerTests pasan contra Postgres real, incluido el choque de placa
  duplicada, y VehicleRepository solo se usa desde esta clase.

PARA ENTENDER
  Patrón    Adaptador: traduce el puerto del caso de uso a la tecnología concreta, y traduce los
            errores técnicos a errores de negocio.
  Hilos     Ninguno propio: el driver R2DBC resuelve la consulta sin bloquear y emite en sus
            propios hilos de red.
  Funciones Function en onErrorMap: convierte una excepción en otra.
  Evita     Exponer deleteById de ReactiveCrudRepository a través del puerto, y poner reglas de
            negocio aquí: este archivo solo traduce.
*/
@Component
public class VehicleStoreAdapter implements VehicleStore {

    private final VehicleRepository vehicleRepository;

    public VehicleStoreAdapter(VehicleRepository vehicleRepository) {
        this.vehicleRepository = vehicleRepository;
    }

    @Override
    public Mono<Vehicle> guardar(Vehicle vehiculo) {
        VehicleRow vehicleRow = VehicleMapper.aFila(vehiculo);
        return vehicleRepository
                .save(vehicleRow)
                .onErrorMap(
                        DuplicateKeyException.class,
                        e -> new DuplicatePlateException(vehicleRow.plate()))
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Vehicle> buscarPorId(UUID id) {
        return vehicleRepository.findById(id).map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Boolean> existePlaca(String plate) {
        return vehicleRepository.existsByPlate(plate);
    }

    @Override
    public Flux<Vehicle> listarOperativos(PageParams pagina) {
        return vehicleRepository
                .findOperativos(pagina.size(), pagina.desplazamiento())
                .map(VehicleMapper::aDominio);
    }

    @Override
    public Mono<Long> contarOperativos() {
        return vehicleRepository.countOperativos();
    }
}
