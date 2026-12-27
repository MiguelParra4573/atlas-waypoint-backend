package com.promethea.atlas.waypoint.fleet.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.promethea.atlas.waypoint.common.AuditInfo;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

class VehicleTests {

    // Prueba 7
    @Test
    void unVehiculoNuevoNaceEnIdleSinId() {
        // Dado: no hace falta nada, la fábrica recibe todo

        // Cuando:
        Vehicle vehiculo = Vehicle.nuevo("ABC123", "camioneta", 1000);

        // Entonces:
        assertThat(vehiculo.status()).isEqualTo(VehicleStatus.IDLE);
        assertThat(vehiculo.id()).isNull();
    }

    // Prueba 5
    @Test
    void editarConservaLaPlaca() {
        // Dado:
        UUID id = UUID.randomUUID();
        Vehicle vehicle =
                Vehicle.reconstituir(
                        id, "ABC123", "camioneta", 1000, VehicleStatus.IDLE, AuditInfo.vacia());

        // Cuando:
        Vehicle vehicleEditado = vehicle.editar("camioneta grande", 2000);

        // Entonces: la placa no cambia, ni el id

        assertThat(vehicleEditado.id()).isEqualTo(id);
        assertThat(vehicleEditado.plate()).isEqualTo(vehicle.plate());
        assertThat(vehicleEditado.type()).isEqualTo("camioneta grande");
    }

    // Prueba 9
    @Test
    void dosVehiculosConElMismoIdSonIguales() {
        UUID id = UUID.randomUUID();

        Vehicle vehicle1 =
                Vehicle.reconstituir(
                        id, "ABC123", "camioneta", 1000, VehicleStatus.IDLE, AuditInfo.vacia());

        Vehicle vehicle2 =
                Vehicle.reconstituir(
                        id,
                        "XYZ789",
                        "camioneta grande",
                        2000,
                        VehicleStatus.ACTIVE,
                        AuditInfo.vacia());

        assertThat(vehicle1).isEqualTo(vehicle2);
        assertThat(vehicle1.hashCode()).isEqualTo(vehicle2.hashCode());
    }

    // Prueba extra: paso 10 de Vehicle, sin id solo es igual a sí mismo
    @Test
    void dosVehiculosNuevosNoSonIguales() {
        Vehicle vehicle1 = Vehicle.nuevo("ABC123", "camioneta", 1000);
        Vehicle vehicle2 = Vehicle.nuevo("ABC123", "camioneta", 1000);

        assertThat(vehicle1).isNotEqualTo(vehicle2);
        assertThat(vehicle1.equals(vehicle1)).isTrue();
    }

    // Prueba 2
    @Test
    void unRetiradoNoVuelveAOperar() {

        Vehicle vehicle =
                Vehicle.reconstituir(
                        UUID.randomUUID(),
                        "ABC123",
                        "camioneta",
                        1000,
                        VehicleStatus.DECOMMISSIONED,
                        AuditInfo.vacia());

        assertThatThrownBy(() -> vehicle.cambiarEstado(VehicleStatus.IDLE))
                .isInstanceOf(InvalidVehicleTransitionException.class)
                .hasMessageContaining("DECOMMISSIONED")
                .hasMessageContaining("IDLE");
    }

    // Prueba 3
    @Test
    void unActivoNoSeRetiraDirecto() {

        Vehicle vehicle =
                Vehicle.reconstituir(
                        UUID.randomUUID(),
                        "ABC123",
                        "camioneta",
                        1000,
                        VehicleStatus.ACTIVE,
                        AuditInfo.vacia());

        assertThatThrownBy(vehicle::retirar).isInstanceOf(InvalidVehicleTransitionException.class);
    }

    // Prueba 8
    @Test
    void noSeConstruyeConDatosInvalidos() {

        assertThatThrownBy(() -> Vehicle.nuevo("", "camioneta", 1000))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("vacía");

        String placa21Caracteres = "A".repeat(21);

        assertThatThrownBy(() -> Vehicle.nuevo(placa21Caracteres, "camioneta", 1000))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("20");

        assertThatThrownBy(() -> Vehicle.nuevo("ABC123", "camioneta", -1000))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("capacidad");
    }

    // Prueba 4
    @Test
    void repetirLaMismaTransicionNoFalla() {

        // Dado:
        Vehicle vehicle =
                Vehicle.reconstituir(
                        UUID.randomUUID(),
                        "ABC123",
                        "camioneta",
                        1000,
                        VehicleStatus.MAINTENANCE,
                        AuditInfo.vacia());

        // Cuando:
        Vehicle vehicle2 = vehicle.cambiarEstado(VehicleStatus.MAINTENANCE);

        // Entonces: no falla y devuelve el mismo objeto
        assertThat(vehicle2).isSameAs(vehicle);
    }

    // Prueba 6
    @Test
    void exigeSinEntregasEnTransitoSoloAlSacarDeOperacion() {

        assertThat(VehicleStatus.ACTIVE.exigeSinEntregasEnTransito(VehicleStatus.MAINTENANCE))
                .isTrue();
        assertThat(VehicleStatus.IDLE.exigeSinEntregasEnTransito(VehicleStatus.DECOMMISSIONED))
                .isTrue();
        assertThat(
                        VehicleStatus.MAINTENANCE.exigeSinEntregasEnTransito(
                                VehicleStatus.DECOMMISSIONED))
                .isTrue();
        assertThat(VehicleStatus.IDLE.exigeSinEntregasEnTransito(VehicleStatus.MAINTENANCE))
                .isFalse();
        assertThat(VehicleStatus.MAINTENANCE.exigeSinEntregasEnTransito(VehicleStatus.IDLE))
                .isFalse();
    }

    private static final Set<List<VehicleStatus>> PERMITIDOS =
            Set.of(
                    List.of(VehicleStatus.IDLE, VehicleStatus.ACTIVE),
                    List.of(VehicleStatus.ACTIVE, VehicleStatus.IDLE),
                    List.of(VehicleStatus.IDLE, VehicleStatus.MAINTENANCE),
                    List.of(VehicleStatus.ACTIVE, VehicleStatus.MAINTENANCE),
                    List.of(VehicleStatus.MAINTENANCE, VehicleStatus.IDLE),
                    List.of(VehicleStatus.IDLE, VehicleStatus.DECOMMISSIONED),
                    List.of(VehicleStatus.MAINTENANCE, VehicleStatus.DECOMMISSIONED));

    static Stream<Arguments> todosLosPares() {
        return Stream.of(VehicleStatus.values()).flatMap(VehicleTests::paresDesde);
    }

    private static Stream<Arguments> paresDesde(VehicleStatus origen) {
        return Stream.of(VehicleStatus.values()).map(destino -> caso(origen, destino));
    }

    private static Arguments caso(VehicleStatus origen, VehicleStatus destino) {
        return Arguments.of(origen, destino, PERMITIDOS.contains(List.of(origen, destino)));
    }

    // Prueba  1
    @ParameterizedTest(name = "{0} a {1}: {2}")
    @MethodSource("todosLosPares")
    void soloSietePasesEstanPermitidos(
            VehicleStatus origen, VehicleStatus destino, boolean esperado) {
        assertThat(origen.puedePasarA(destino)).isEqualTo(esperado);
    }

    @Test
    void lasCopiasConservanLaExencion() {
        var exencion = new ExencionPicoPlaca("Salvoconducto", null);
        Vehicle vehiculo = Vehicle.nuevo("PBA1234", "VAN", 10).conExencion(exencion);

        assertThat(vehiculo.editar("CAR", null).exencion()).isEqualTo(exencion);
        assertThat(vehiculo.conPlaca("PBA9999").exencion()).isEqualTo(exencion);
        assertThat(vehiculo.cambiarEstado(VehicleStatus.MAINTENANCE).exencion())
                .isEqualTo(exencion);
        assertThat(vehiculo.conExencion(null).exencion()).isNull();
    }
}
