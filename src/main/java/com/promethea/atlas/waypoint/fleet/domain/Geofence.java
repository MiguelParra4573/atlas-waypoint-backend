package com.promethea.atlas.waypoint.fleet.domain;

import java.time.OffsetDateTime;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.data.annotation.CreatedDate;
import org.springframework.data.annotation.Id;
import org.springframework.data.relational.core.mapping.Table;

/**
 * Zona de operación asignable a vehículos; insumo de la regla {@code GEOFENCE_EXIT}.
 *
 * @param polygon arreglo JSON de vértices {@code [{"lat":..,"lon":..}, ...]}; el anillo se cierra
 *     en la aplicación y se evalúa con ray casting, sin PostGIS. La columna es {@code text} y no
 *     {@code jsonb}: jsonb exigiría el tipo {@code Json} del driver r2dbc-postgresql, que está en
 *     scope {@code runtime}, y acoplaría las entidades a él; la estructura la valida la aplicación
 * @param speedLimitKmh límite de la zona; si es nulo rige el límite global de configuración
 * @param fleetWide si es verdadera, la geocerca vigila a toda la flota sin filas en {@code
 *     vehicle_geofence} (decisión G-WPT-029)
 * @param purpose para qué sirve; no cambia qué se evalúa
 */
@Table("geofence")
public record Geofence(
        @Id @Nullable UUID id,
        String name,
        String polygon,
        @Nullable Integer speedLimitKmh,
        boolean active,
        @CreatedDate @Nullable OffsetDateTime createdAt,
        boolean fleetWide,
        GeofencePurpose purpose) {

    public static Geofence nueva(String name, String polygon, @Nullable Integer speedLimitKmh) {
        return nueva(name, polygon, speedLimitKmh, false);
    }

    public static Geofence nueva(
            String name, String polygon, @Nullable Integer speedLimitKmh, boolean fleetWide) {
        return new Geofence(
                null, name, polygon, speedLimitKmh, true, null, fleetWide, GeofencePurpose.OTHER);
    }

    public Geofence conActividad(boolean activa) {
        return new Geofence(
                id, name, polygon, speedLimitKmh, activa, createdAt, fleetWide, purpose);
    }

    public Geofence editada(String polygon, @Nullable Integer speedLimitKmh) {
        return new Geofence(
                id, name, polygon, speedLimitKmh, active, createdAt, fleetWide, purpose);
    }

    public Geofence renombrada(String nuevoNombre) {
        return new Geofence(
                id, nuevoNombre, polygon, speedLimitKmh, active, createdAt, fleetWide, purpose);
    }

    public Geofence conAlcance(boolean paraToda) {
        return new Geofence(id, name, polygon, speedLimitKmh, active, createdAt, paraToda, purpose);
    }

    public Geofence conProposito(GeofencePurpose nuevo) {
        return new Geofence(id, name, polygon, speedLimitKmh, active, createdAt, fleetWide, nuevo);
    }

    public Geofence {
        if (name.isBlank()) {
            throw new IllegalArgumentException("name no puede estar en blanco");
        }
    }
}
