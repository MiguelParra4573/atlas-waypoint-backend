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

    /**
     * Atributo de la petición con el que un controlador precisa la acción cuando la ruta no basta.
     * Sustituye a la derivada: sigue siendo una fila por petición.
     */
    public static final String ATRIBUTO = AccionAuditada.class.getName() + ".accion";

    /**
     * Atributo con los id ({@code List<UUID>}) de lo que guardó una petición sobre varias entidades
     * a la vez. Van en el detalle de su única fila.
     */
    public static final String ATRIBUTO_ENTIDADES = AccionAuditada.class.getName() + ".entidades";

    public static final String CAMBIAR_ROL = "CAMBIAR_ROL";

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
                    "kpi-settings",
                    "holidays",
                    "distribution-centers",
                    "delivery-window-templates",
                    "work-schedules",
                    "workdays",
                    "gps-devices",
                    "vehicle-types",
                    "alerts");

    /** Van por POST porque llevan un cuerpo, pero no guardan nada. */
    private static final Set<String> SOLO_CONSULTAN = Set.of("workdays/preview");

    /** Su {@code POST /x/bulk} carga varias de una vez. */
    private static final Set<String> CON_CARGA_MASIVA = Set.of("holidays", "workdays");

    private static final Set<String> ESCRITURAS = Set.of("POST", "PUT", "PATCH", "DELETE");

    private static final Set<String> RELACIONES = Set.of("driver", "geofences", "vehicle");

    /** Devuelve la acción auditable de esa petición, o vacío si no se audita. */
    public static Optional<AccionAuditada> derivar(String metodo, String ruta) {
        if (!ESCRITURAS.contains(metodo)) {
            return Optional.empty();
        }
        String limpia = ruta.replaceAll("^/+|/+$", "");
        String[] segmentos = limpia.split("/", -1);
        if (SOLO_CONSULTAN.contains(limpia) || !RAICES.contains(segmentos[0])) {
            return Optional.empty();
        }
        // POST /alerts/acknowledge actúa sobre la colección: la acción va donde iría la entidad.
        if (segmentos.length == 2
                && "alerts".equals(segmentos[0])
                && "acknowledge".equals(segmentos[1])) {
            return Optional.of(new AccionAuditada("RECONOCER", segmentos[0], null, null));
        }
        // En /alert-rules/custom/{id}, "custom" es una subcolección: la entidad va un segmento más
        // adentro. Lo mismo con "centers" en /work-schedules/centers/{centerId}.
        boolean enSubcoleccion =
                segmentos.length > 1
                        && switch (segmentos[0]) {
                            case "alert-rules" -> "custom".equals(segmentos[1]);
                            case "work-schedules" -> "centers".equals(segmentos[1]);
                            default -> false;
                        };
        int posicion = enSubcoleccion ? 2 : 1;
        UUID id = null;
        String referencia = posicion == 2 ? segmentos[1] : null;
        if (segmentos.length > posicion) {
            id = comoUuid(segmentos[posicion]);
            if (id == null && segmentos[posicion].matches("[A-Za-z0-9_-]{1,60}")) {
                referencia = segmentos[posicion];
            }
        }
        String sufijo = segmentos.length > posicion + 1 ? segmentos[posicion + 1] : null;
        // Una carga no es el alta de uno: se distingue en la consulta de auditoría.
        String accion =
                CON_CARGA_MASIVA.contains(segmentos[0]) && "bulk".equals(referencia)
                        ? "CARGA_MASIVA"
                        // Una ruta siempre tiene vehículo: no se asigna, se cambia.
                        : "workdays".equals(segmentos[0]) && "vehicle".equals(sufijo)
                                ? "CAMBIAR_VEHICULO"
                                : accion(metodo, sufijo);
        return Optional.of(new AccionAuditada(accion, segmentos[0], id, referencia));
    }

    /** La misma entidad con la acción que precisó el controlador, si precisó alguna. */
    AccionAuditada precisada(@Nullable String precisa) {
        return precisa == null
                ? this
                : new AccionAuditada(precisa, entityType, entityId, referencia);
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
            case "reopen" -> "REABRIR";
            case "cancel" -> "CANCELAR";
            case "fail" -> "REGISTRAR_NO_ENTREGA";
            case "acknowledge" -> "RECONOCER";
            case "resolve" -> "RESOLVER";
            case "status" -> "CAMBIAR_ESTADO";
            case "role" -> CAMBIAR_ROL;
            case "reset-password" -> "RESTABLECER_CONTRASENA";
            // Una sesión o todas: la ruta guardada dice cuál.
            case "sessions" -> "CERRAR_SESION";
            case "permissions" -> "CAMBIAR_PERMISOS";
            case "token" -> "GENERAR_TOKEN";
            case "route" -> "TRAZAR_RUTA";
            case "order" -> "REORDENAR_PARADAS";
            case "packages" -> metodo.equals("DELETE") ? "QUITAR_PAQUETE" : "AGREGAR_PAQUETE";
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
