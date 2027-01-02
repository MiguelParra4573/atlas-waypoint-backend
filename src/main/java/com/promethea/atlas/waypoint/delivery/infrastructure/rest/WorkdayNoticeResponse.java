package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import com.promethea.atlas.waypoint.delivery.application.AvisoDeLaTarde;
import com.promethea.atlas.waypoint.delivery.application.PaqueteSinProgramar;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/** El aviso de la tarde anterior; las dos listas van vacías fuera de hora. */
public record WorkdayNoticeResponse(
        List<NoticeDate> notices, List<UnscheduledPackage> unscheduledPackages) {

    public record NoticeDate(
            LocalDate date,
            List<NoticeDraft> draftWorkdays,
            List<NoticeIssues> workdaysWithIssues,
            List<NoticeVehicle> vehiclesWithoutRoute) {}

    public record NoticeDraft(UUID id, String plate, String centerName) {}

    public record NoticeIssues(UUID id, String plate, String centerName, List<String> issues) {}

    public record NoticeVehicle(UUID id, String plate) {}

    public record UnscheduledPackage(
            UUID deliveryId, String code, String recipient, String reason) {}

    static WorkdayNoticeResponse desde(AvisoDeLaTarde aviso) {
        return new WorkdayNoticeResponse(
                aviso.notices().stream().map(WorkdayNoticeResponse::fecha).toList(),
                aviso.unscheduledPackages().stream().map(WorkdayNoticeResponse::paquete).toList());
    }

    private static NoticeDate fecha(AvisoDeLaTarde.PorFecha f) {
        return new NoticeDate(
                f.date(),
                f.draftWorkdays().stream()
                        .map(r -> new NoticeDraft(r.id(), r.plate(), r.centerName()))
                        .toList(),
                f.workdaysWithIssues().stream()
                        .map(
                                r ->
                                        new NoticeIssues(
                                                r.id(),
                                                r.plate(),
                                                r.centerName(),
                                                r.issues().stream().map(Enum::name).toList()))
                        .toList(),
                f.vehiclesWithoutRoute().stream()
                        .map(v -> new NoticeVehicle(v.id(), v.plate()))
                        .toList());
    }

    private static UnscheduledPackage paquete(PaqueteSinProgramar p) {
        return new UnscheduledPackage(p.deliveryId(), p.code(), p.recipient(), p.reason().name());
    }
}
