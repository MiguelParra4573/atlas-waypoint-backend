package com.promethea.atlas.waypoint.alert.domain;

import com.promethea.atlas.waypoint.common.AuditInfo;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/** Un día sin pico y placa. Hay como mucho uno por fecha. */
public record Feriado(
        @Nullable UUID id,
        LocalDate fecha,
        String nombre,
        ClaseDeFeriado clase,
        AuditInfo auditoria) {

    /** La zona en la que se decide qué día es. */
    public static final ZoneId ZONA = ZoneId.of("America/Guayaquil");

    public static final int NOMBRE_MAXIMO = 120;
    public static final int ANIO_MINIMO = 2000;
    public static final int ANIO_MAXIMO = 2100;

    public Feriado {
        if (fecha.getYear() < ANIO_MINIMO || fecha.getYear() > ANIO_MAXIMO) {
            throw new FeriadoInvalidoException(
                    "date", "El año debe estar entre " + ANIO_MINIMO + " y " + ANIO_MAXIMO);
        }
        nombre = nombre.strip();
        if (nombre.isEmpty() || nombre.length() > NOMBRE_MAXIMO) {
            throw new FeriadoInvalidoException(
                    "name", "El nombre debe tener entre 1 y " + NOMBRE_MAXIMO + " caracteres");
        }
    }

    public static Feriado nuevo(LocalDate fecha, String nombre, ClaseDeFeriado clase) {
        return new Feriado(null, fecha, nombre, clase, AuditInfo.vacia());
    }

    /** Copia con otros datos; conserva el id y la auditoría. */
    public Feriado editar(LocalDate nuevaFecha, String nuevoNombre, ClaseDeFeriado nuevaClase) {
        return new Feriado(id, nuevaFecha, nuevoNombre, nuevaClase, auditoria);
    }
}
