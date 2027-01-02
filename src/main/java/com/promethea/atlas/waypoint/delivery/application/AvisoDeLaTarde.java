package com.promethea.atlas.waypoint.delivery.application;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** Lo que falta planificar para los siguientes días laborables; vacío fuera de hora. */
public record AvisoDeLaTarde(
        List<PorFecha> notices, List<PaqueteSinProgramar> unscheduledPackages) {

    public record PorFecha(
            LocalDate date,
            List<Ruta> draftWorkdays,
            List<RutaConProblemas> workdaysWithIssues,
            List<Vehiculo> vehiclesWithoutRoute) {}

    public record Ruta(UUID id, String plate, String centerName) {}

    public record RutaConProblemas(
            UUID id, String plate, String centerName, List<ProblemaDeJornada> issues) {}

    public record Vehiculo(UUID id, String plate) {}
}
