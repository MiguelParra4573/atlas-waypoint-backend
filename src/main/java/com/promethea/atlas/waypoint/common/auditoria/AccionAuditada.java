package com.promethea.atlas.waypoint.common.auditoria;

import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

/**
 * Lo que una petición de escritura significa para la auditoría: acción, tipo de entidad y, si el
 * segundo segmento es un UUID, la entidad. {@code referencia} guarda ese segmento cuando no es un
 * UUID (por ejemplo el tipo de una regla de alerta).
 */
public record AccionAuditada(
        String accion, String entityType, @Nullable UUID entityId, @Nullable String referencia) {

    private static final Set<String> RAICES =
            Set.of(
                    "vehicles",
                    "drivers",
                    "geofences",
                    "locations",
                    "deliveries",
                    "users",
                    "roles",
                    "alert-rules",
                    "holidays",
                    "distribution-centers",
                    "delivery-window-templates",
                    "gps-devices",
                    "vehicle-types");

    private static final Set<String> ESCRITURAS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final Set<String> RELACIONES = Set.of("driver", "geofences", "vehicle");

    /** Devuelve la acción auditable de esa petición, o vacío si no se audita. */
    public static Optional<AccionAuditada> derivar(String metodo, String ruta) {
        if (!ESCRITURAS.contains(metodo)) {
            return Optional.empty();
        }
        String[] segmentos = ruta.replaceAll("^/+|/+$", "").split("/", -1);
        if (segmentos.length == 0 || !RAICES.contains(segmentos[0])) {
            return Optional.empty();
        }
        UUID id = null;
        String referencia = null;
        if (segmentos.length > 1) {
            id = comoUuid(segmentos[1]);
            if (id == null && segmentos[1].matches("[A-Za-z0-9_-]{1,60}")) {
                referencia = segmentos[1];
            }
        }
        String sufijo = segmentos.length > 2 ? segmentos[2] : null;
        return Optional.of(
                new AccionAuditada(accion(metodo, sufijo), segmentos[0], id, referencia));
    }

    private static String accion(String metodo, @Nullable String sufijo) {
        if (sufijo == null) {
            return switch (metodo) {
                case "POST" -> "CREAR";
                case "DELETE" -> "BAJA";
                default -> "EDITAR";
            };
        }
        String s = sufijo.toLowerCase(Locale.ROOT);
        if (RELACIONES.contains(s)) {
            return metodo.equals("DELETE") ? "DESASIGNAR" : "ASIGNAR";
        }
        return switch (s) {
            case "decommission", "deactivate", "disable" -> "BAJA";
            case "reactivate", "activate", "enable" -> "REACTIVAR";
            case "assign" -> "ASIGNAR";
            case "unassign", "release" -> "DESASIGNAR";
            case "confirm" -> "CONFIRMAR";
            case "acknowledge" -> "RECONOCER";
            case "resolve" -> "RESOLVER";
            case "status" -> "CAMBIAR_ESTADO";
            case "role" -> "CAMBIAR_ROL";
            case "permissions" -> "CAMBIAR_PERMISOS";
            case "token" -> "GENERAR_TOKEN";
            default ->
                    metodo.equals("DELETE") ? "BAJA" : s.toUpperCase(Locale.ROOT).replace('-', '_');
        };
    }

    private static @Nullable UUID comoUuid(String texto) {
        try {
            return UUID.fromString(texto);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
