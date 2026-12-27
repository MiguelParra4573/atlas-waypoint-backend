package com.promethea.atlas.waypoint.alert.application;

import java.util.List;
import java.util.Set;
import java.util.UUID;

/**
 * El resultado de reconocer varias alertas, cada lista en el orden en que se pidieron.
 *
 * @param omitidas las que no existen o ya no estaban activas
 */
public record ReconocimientoMultiple(List<UUID> reconocidas, List<UUID> omitidas) {

    static ReconocimientoMultiple de(List<UUID> pedidas, Set<UUID> cambiadas) {
        return new ReconocimientoMultiple(
                pedidas.stream().filter(cambiadas::contains).toList(),
                pedidas.stream().filter(id -> !cambiadas.contains(id)).toList());
    }
}
