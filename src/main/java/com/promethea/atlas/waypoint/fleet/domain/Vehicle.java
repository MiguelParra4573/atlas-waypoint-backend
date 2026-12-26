package com.promethea.atlas.waypoint.fleet.domain;

import com.promethea.atlas.waypoint.common.AuditInfo;
import java.util.Objects;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

public final class Vehicle {

    @Nullable private final UUID id;

    private final String plate;

    private final String type;

    @Nullable private final Integer capacityKg;

    private final VehicleStatus status;

    private final AuditInfo auditoria;

    @Nullable private final ExencionPicoPlaca exencion;

    private Vehicle(
            @Nullable UUID id,
            String plate,
            String type,
            @Nullable Integer capacityKg,
            VehicleStatus status,
            AuditInfo auditoria,
            @Nullable ExencionPicoPlaca exencion) {
        if (plate.isBlank()) {
            throw new IllegalArgumentException("La placa no puede estar vacía.");
        }
        if (plate.length() > 20) {
            throw new IllegalArgumentException(
                    "La placa no puede tener más de 20 caracteres: " + plate);
        }
        if (type.isBlank()) {
            throw new IllegalArgumentException("El tipo no puede estar vacío.");
        }
        if (capacityKg != null && capacityKg < 0) {
            throw new IllegalArgumentException("La capacidad no puede ser negativa.");
        }
        this.id = id;
        this.plate = plate;
        this.type = type;
        this.capacityKg = capacityKg;
        this.status = status;
        this.auditoria = auditoria;
        this.exencion = exencion;
    }

    public static Vehicle nuevo(String plate, String type, @Nullable Integer capacityKg) {
        return new Vehicle(
                null, plate, type, capacityKg, VehicleStatus.IDLE, AuditInfo.vacia(), null);
    }

    public static Vehicle reconstituir(
            UUID id,
            String plate,
            String type,
            @Nullable Integer capacityKg,
            VehicleStatus status,
            AuditInfo auditoria) {
        return reconstituir(id, plate, type, capacityKg, status, auditoria, null);
    }

    public static Vehicle reconstituir(
            UUID id,
            String plate,
            String type,
            @Nullable Integer capacityKg,
            VehicleStatus status,
            AuditInfo auditoria,
            @Nullable ExencionPicoPlaca exencion) {
        return new Vehicle(id, plate, type, capacityKg, status, auditoria, exencion);
    }

    public Vehicle editar(String type, @Nullable Integer capacityKg) {
        return new Vehicle(
                this.id, this.plate, type, capacityKg, this.status, this.auditoria, this.exencion);
    }

    /** Copia con otra placa; el resto, incluido el estado, no cambia. */
    public Vehicle conPlaca(String nuevaPlaca) {
        return new Vehicle(
                this.id,
                nuevaPlaca,
                this.type,
                this.capacityKg,
                this.status,
                this.auditoria,
                this.exencion);
    }

    /** Copia con esa exención de pico y placa; nula la quita. */
    public Vehicle conExencion(@Nullable ExencionPicoPlaca nueva) {
        return new Vehicle(
                this.id,
                this.plate,
                this.type,
                this.capacityKg,
                this.status,
                this.auditoria,
                nueva);
    }

    public Vehicle cambiarEstado(VehicleStatus destino) {
        if (destino == this.status) {
            return this;
        }
        if (!this.status.puedePasarA(destino)) {
            throw new InvalidVehicleTransitionException(this.status, destino);
        }
        return new Vehicle(
                this.id,
                this.plate,
                this.type,
                this.capacityKg,
                destino,
                this.auditoria,
                this.exencion);
    }

    public Vehicle retirar() {
        return this.cambiarEstado(VehicleStatus.DECOMMISSIONED);
    }

    public @Nullable UUID id() {
        return id;
    }

    public String plate() {
        return plate;
    }

    public String type() {
        return type;
    }

    public @Nullable Integer capacityKg() {
        return capacityKg;
    }

    public VehicleStatus status() {
        return status;
    }

    public AuditInfo auditoria() {
        return auditoria;
    }

    public @Nullable ExencionPicoPlaca exencion() {
        return exencion;
    }

    @Override
    public boolean equals(@Nullable Object o) {
        if (this == o) return true;
        if (!(o instanceof Vehicle other)) return false;
        return id != null && id.equals(other.id);
    }

    @Override
    public int hashCode() {
        return Objects.hashCode(id);
    }

    public boolean puedeRecibirEntregas() {
        return status.puedeRecibirEntregas();
    }
}
