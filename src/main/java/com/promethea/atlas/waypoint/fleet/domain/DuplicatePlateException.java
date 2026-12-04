package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.BusinessRuleException;
import java.util.Optional;

/*
CLASE       DuplicatePlateException (excepción, domain)
PARA QUÉ    Dice que la placa ya pertenece a otro vehículo registrado.
SE USA EN   VehicleService al crear, y VehicleStoreAdapter al traducir el choque contra la base.

QUIÉN LA LANZA
  VehicleService, si el puerto dice que la placa ya existe antes de insertar.
  VehicleStoreAdapter, si el INSERT choca contra la restricción única uk_vehicle_plate: es el caso
  de dos altas simultáneas con la misma placa, que la comprobación previa no ve.

CUÁNDO
  Solo en la etapa Crear. La placa no se edita después, así que no puede repetirse en otra etapa.

CÓMO SE MUESTRA
  422 con un ProblemDetail que nombra el campo plate. La traduce ProblemDetailsHandler a través de
  la clase base BusinessRuleException de common.

PASOS EN ORDEN
  1. Hacer que extienda BusinessRuleException, del paquete common.
  2. Recibir la placa en el constructor y armar un mensaje que la nombre.
  3. Sobrescribir campo() para que devuelva Optional.of("plate"): así el manejador de errores
     nombra el campo inválido sin conocer esta clase.

LISTO CUANDO
  Dos POST a /vehicles con la misma placa: el segundo responde 422 y en la tabla queda una sola
  fila con esa placa.

PARA ENTENDER
  Patrón    Traducción de excepciones; además, la regla vive en dos lugares a propósito: la
            comprobación previa da un mensaje claro y la restricción de la base garantiza la regla.
  Hilos     No aplica: es un valor.
  Funciones Function: onErrorMap(DuplicateKeyException.class, e -> new DuplicatePlateException(...))
            en el adaptador convierte el error técnico en uno de negocio.
  Evita     Confiar solo en existsByPlate: entre la consulta y el INSERT otra petición puede ganar.
*/
public class DuplicatePlateException extends BusinessRuleException {

    public DuplicatePlateException(String plate) {
        super("La placa " + plate + " ya pertenece a otro vehículo registrado");
    }

    @Override
    public Optional<String> campo() {
        return Optional.of("plate");
    }
}
