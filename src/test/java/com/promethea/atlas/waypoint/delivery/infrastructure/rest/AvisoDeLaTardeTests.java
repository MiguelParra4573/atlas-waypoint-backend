package com.promethea.atlas.waypoint.delivery.infrastructure.rest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.context.annotation.Primary;

/** El aviso de la tarde anterior por HTTP (P23, B14). */
@Import(AvisoDeLaTardeTests.ConRelojMovible.class)
class AvisoDeLaTardeTests extends JornadasPorApi {

    /** La hora del sistema hasta que una prueba fije otra. */
    static class RelojMovible extends Clock {
        volatile Instant fijo;

        @Override
        public Instant instant() {
            Instant ahora = fijo;
            return ahora == null ? Instant.now() : ahora;
        }

        @Override
        public ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(ZoneId zona) {
            return Clock.fixed(instant(), zona);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ConRelojMovible {
        @Bean
        @Primary
        RelojMovible relojMovible() {
            return new RelojMovible();
        }
    }

    @Autowired RelojMovible reloj;

    /** El aviso de {@code dia} se consulta la tarde de {@code vispera}. */
    private LocalDate vispera;

    private LocalDate dia;

    @BeforeEach
    void sinFeriados() {
        ejecutar("DELETE FROM holiday");
        vispera = dias.get(0);
        dia = dias.get(1);
    }

    @AfterEach
    void volverAlRelojDelSistema() {
        reloj.fijo = null;
    }

    private void son(LocalDate fecha, String hora) {
        reloj.fijo =
                fecha.atTime(LocalTime.parse(hora)).atZone(DeliveryWindowTemplate.ZONA).toInstant();
    }

    private WorkdayNoticeResponse aviso() {
        return client.get()
                .uri("/workday-notices/current")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody(WorkdayNoticeResponse.class)
                .returnResult()
                .getResponseBody();
    }

    private static List<LocalDate> fechas(WorkdayNoticeResponse aviso) {
        return aviso.notices().stream().map(WorkdayNoticeResponse.NoticeDate::date).toList();
    }

    private void pasar(UUID id, String accion, int version) {
        client.post()
                .uri("/workdays/{id}/" + accion, id)
                .bodyValue(Map.of("version", version))
                .exchange()
                .expectStatus()
                .isOk();
    }

    private UUID ruta(String placa, String codigo) {
        return guardar(fila(codigo, placa, dia, -0.2)).get(0).id();
    }

    /** Un horario propio para el centro, de 8:00 a {@code salida} todos los días menos uno. */
    private void horario(UUID delCentro, String salida, DayOfWeek libre) {
        List<Map<String, Object>> semana =
                Arrays.stream(DayOfWeek.values())
                        .filter(d -> d != libre)
                        .map(
                                d ->
                                        Map.<String, Object>of(
                                                "dayOfWeek",
                                                d.getValue(),
                                                "start",
                                                "08:00",
                                                "end",
                                                salida))
                        .toList();
        client.put()
                .uri("/work-schedules/centers/{id}", delCentro)
                .bodyValue(
                        Map.of(
                                "days", semana,
                                "loadMinutes", 60,
                                "closingMarginMinutes", 60,
                                "noticeMinutes", 120,
                                "serviceMinutes", 5))
                .exchange()
                .expectStatus()
                .isOk();
    }

    @Test
    void diceLoQueFaltaPorPlanificar() {
        vehiculo("PBC-1234");
        vehiculo("PBD-1234");
        vehiculo("PBE-1234");
        UUID borrador = ruta("PBA-1234", "BORRADOR");
        UUID enTaller = ruta("PBB-1234", "TALLER");
        UUID lista = ruta("PBC-1234", "LISTA");
        UUID cancelada = ruta("PBD-1234", "LIBRE");
        pasar(enTaller, "confirm", 0);
        pasar(lista, "confirm", 0);
        pasar(cancelada, "cancel", 0);
        ejecutar("UPDATE vehicle SET status = 'MAINTENANCE' WHERE plate = 'PBB-1234'");
        // Pasarse de hora no impide salir.
        ejecutar(
                "UPDATE workday SET planned_return_at = return_limit_at + interval '1 hour'"
                        + " WHERE id = '"
                        + lista
                        + "'");
        son(vispera, "17:00");

        WorkdayNoticeResponse aviso = aviso();

        assertThat(fechas(aviso)).containsExactly(dia);
        WorkdayNoticeResponse.NoticeDate delDia = aviso.notices().get(0);
        assertThat(delDia.draftWorkdays())
                .containsExactly(
                        new WorkdayNoticeResponse.NoticeDraft(borrador, "PBA-1234", "Norte"));
        assertThat(delDia.workdaysWithIssues())
                .containsExactly(
                        new WorkdayNoticeResponse.NoticeIssues(
                                enTaller, "PBB-1234", "Norte", List.of("VEHICLE_NOT_OPERATIONAL")));
        assertThat(delDia.vehiclesWithoutRoute())
                .extracting(WorkdayNoticeResponse.NoticeVehicle::plate)
                .containsExactly("PBD-1234", "PBE-1234");
        assertThat(aviso.unscheduledPackages())
                .extracting(
                        WorkdayNoticeResponse.UnscheduledPackage::code,
                        WorkdayNoticeResponse.UnscheduledPackage::reason)
                .containsExactly(tuple("LIBRE", "FREE"));
    }

    @Test
    void unNoEntregadoCuentaMientrasNoTengaOtroIntento() {
        ruta("PBA-1234", "REINTENTADO");
        ruta("PBB-1234", "FALLIDO");
        ejecutar(
                "UPDATE delivery SET status = 'NOT_DELIVERED',"
                        + " failure_reason = 'RECIPIENT_ABSENT'");
        ejecutar(
                "INSERT INTO delivery (origin_location_id, destination_location_id, planned_start,"
                        + " planned_end, status, package_code, attempt, recipient, cargo_kg)"
                        + " SELECT origin_location_id, destination_location_id, planned_start,"
                        + " planned_end, 'DELIVERED', package_code, 2, recipient, cargo_kg"
                        + " FROM delivery WHERE package_code = 'REINTENTADO'");
        // Una entrega suelta, sin código, pendiente.
        ejecutar(
                "INSERT INTO delivery (origin_location_id, destination_location_id, planned_start,"
                        + " planned_end, status, cargo_kg)"
                        + " SELECT origin_location_id, destination_location_id, planned_start,"
                        + " planned_end, 'PENDING', 1 FROM delivery"
                        + " WHERE package_code = 'FALLIDO'");
        son(vispera, "17:00");

        assertThat(aviso().unscheduledPackages())
                .extracting(
                        WorkdayNoticeResponse.UnscheduledPackage::code,
                        WorkdayNoticeResponse.UnscheduledPackage::reason)
                .containsExactly(tuple("FALLIDO", "NOT_DELIVERED"));
    }

    @Test
    void cadaCentroAvisaSegunSuHorario() {
        UUID sur = centro("Sur");
        horario(sur, "20:00", dia.getDayOfWeek());

        son(vispera, "17:00");
        assertThat(fechas(aviso())).containsExactly(dia);

        son(vispera, "18:00");
        // El sur trabaja todos los días menos ese de la semana, fines de semana incluidos.
        LocalDate delSur = vispera.plusDays(1).equals(dia) ? dia.plusDays(1) : vispera.plusDays(1);
        assertThat(fechas(aviso()))
                .containsExactlyElementsOf(Stream.of(dia, delSur).sorted().toList());
    }

    @Test
    void unFeriadoNoEsLaborableYUnaSuspensionSi() {
        son(vispera, "17:00");
        ejecutar(
                "INSERT INTO holiday (date, name, kind) VALUES ('"
                        + dia
                        + "', 'Prueba', 'SUSPENSION')");
        assertThat(fechas(aviso())).containsExactly(dia);

        ejecutar("UPDATE holiday SET kind = 'FERIADO'");
        assertThat(fechas(aviso())).containsExactly(dias.get(2));
    }

    @Test
    void fueraDeHoraOSinCentrosActivosNoDiceNada() {
        ruta("PBA-1234", "A");
        son(vispera, "10:00");
        assertThat(aviso()).isEqualTo(new WorkdayNoticeResponse(List.of(), List.of()));

        son(vispera, "17:00");
        ejecutar("UPDATE distribution_center SET active = false");
        assertThat(aviso()).isEqualTo(new WorkdayNoticeResponse(List.of(), List.of()));
    }
}
