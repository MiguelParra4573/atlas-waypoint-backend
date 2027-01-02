package com.promethea.atlas.waypoint.common.auditoria;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

class AccionAuditadaTests {

    private static final String ID = "3f2b8c1e-5a4d-4e6f-8b7a-1c2d3e4f5a6b";

    @ParameterizedTest
    @CsvSource({
        "POST,/vehicles,CREAR",
        "PUT,/vehicles/" + ID + ",EDITAR",
        "PATCH,/vehicles/" + ID + "/status,CAMBIAR_ESTADO",
        "POST,/vehicles/" + ID + "/decommission,BAJA",
        "DELETE,/locations/" + ID + ",BAJA",
        "POST,/drivers/" + ID + "/reactivate,REACTIVAR",
        "PUT,/drivers/" + ID + "/vehicle,ASIGNAR",
        "POST,/drivers/" + ID + "/release,DESASIGNAR",
        "PUT,/vehicles/" + ID + "/geofences/" + ID + ",ASIGNAR",
        "DELETE,/vehicles/" + ID + "/geofences/" + ID + ",DESASIGNAR",
        "POST,/deliveries/" + ID + "/confirm,CONFIRMAR",
        "POST,/deliveries/" + ID + "/fail,REGISTRAR_NO_ENTREGA",
        "PUT,/users/" + ID + "/role,CAMBIAR_ROL",
        "POST,/users,CREAR",
        "PUT,/users/" + ID + ",EDITAR",
        "POST,/users/" + ID + "/reset-password,RESTABLECER_CONTRASENA",
        "DELETE,/users/" + ID + "/sessions/" + ID + ",CERRAR_SESION",
        "DELETE,/users/" + ID + "/sessions,CERRAR_SESION",
        "PUT,/alert-rules/SPEEDING,EDITAR",
        "PUT,/alert-rules/pico-y-placa,EDITAR",
        "PUT,/work-schedules/default,EDITAR",
        "PUT,/work-schedules/centers/" + ID + ",EDITAR",
        "DELETE,/work-schedules/centers/" + ID + ",BAJA",
        "PUT,/workdays/" + ID + "/order,REORDENAR_PARADAS",
        "POST,/workdays/" + ID + "/packages,AGREGAR_PAQUETE",
        "DELETE,/workdays/" + ID + "/packages/" + ID + ",QUITAR_PAQUETE",
        "POST,/workdays/" + ID + "/confirm,CONFIRMAR",
        "POST,/workdays/" + ID + "/reopen,REABRIR",
        "POST,/workdays/" + ID + "/cancel,CANCELAR",
        "PUT,/workdays/" + ID + "/vehicle,CAMBIAR_VEHICULO",
        "POST,/holidays,CREAR",
        "POST,/holidays/bulk,CARGA_MASIVA",
        "PUT,/holidays/" + ID + ",EDITAR",
        "DELETE,/holidays/" + ID + ",BAJA",
        "POST,/alert-rules/custom,CREAR",
        "PUT,/alert-rules/custom/" + ID + ",EDITAR",
        "DELETE,/alert-rules/custom/" + ID + ",BAJA",
        "POST,/alerts/" + ID + "/acknowledge,RECONOCER",
        "POST,/alerts/acknowledge,RECONOCER"
    })
    void derivaLaAccion(String metodo, String ruta, String esperada) {
        assertThat(AccionAuditada.derivar(metodo, ruta))
                .hasValueSatisfying(a -> assertThat(a.accion()).isEqualTo(esperada));
    }

    @Test
    void tomaTipoEIdDeLosPrimerosSegmentos() {
        AccionAuditada a =
                AccionAuditada.derivar("PUT", "/vehicles/" + ID + "/status").orElseThrow();

        assertThat(a.entityType()).isEqualTo("vehicles");
        assertThat(a.entityId()).isEqualTo(UUID.fromString(ID));
        assertThat(a.referencia()).isNull();
    }

    @Test
    void elReconocimientoPorLoteNoApuntaAUnaSolaEntidad() {
        AccionAuditada a = AccionAuditada.derivar("POST", "/alerts/acknowledge").orElseThrow();

        assertThat(a.entityType()).isEqualTo("alerts");
        assertThat(a.entityId()).isNull();
        assertThat(a.referencia()).isNull();
    }

    @Test
    void unSegmentoQueNoEsUuidQuedaComoReferencia() {
        AccionAuditada a = AccionAuditada.derivar("PUT", "/alert-rules/SPEEDING").orElseThrow();

        assertThat(a.entityId()).isNull();
        assertThat(a.referencia()).isEqualTo("SPEEDING");
    }

    @Test
    void enUnaReglaPropiaLaEntidadEsLaDelSegmentoSiguienteACustom() {
        AccionAuditada a = AccionAuditada.derivar("PUT", "/alert-rules/custom/" + ID).orElseThrow();

        assertThat(a.entityType()).isEqualTo("alert-rules");
        assertThat(a.entityId()).isEqualTo(UUID.fromString(ID));
        assertThat(a.referencia()).isEqualTo("custom");
    }

    @Test
    void cargarJornadasYTrazarlasTienenSuAccion() {
        AccionAuditada carga = AccionAuditada.derivar("POST", "/workdays/bulk").orElseThrow();
        AccionAuditada trazo =
                AccionAuditada.derivar("POST", "/workdays/" + ID + "/route").orElseThrow();

        assertThat(carga.accion()).isEqualTo("CARGA_MASIVA");
        assertThat(carga.referencia()).isEqualTo("bulk");
        assertThat(trazo.accion()).isEqualTo("TRAZAR_RUTA");
        assertThat(trazo.entityId()).isEqualTo(UUID.fromString(ID));
    }

    @ParameterizedTest
    @CsvSource({
        "GET,/vehicles",
        "POST,/auth/login",
        "POST,/auth/password",
        "POST,/ingest/positions",
        "POST,/workdays/preview",
        "GET,/audit"
    })
    void noAuditaLoQueNoEsAdministracion(String metodo, String ruta) {
        assertThat(AccionAuditada.derivar(metodo, ruta)).isEmpty();
    }
}
