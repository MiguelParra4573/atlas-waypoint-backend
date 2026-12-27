package com.promethea.atlas.waypoint.telemetry.infrastructure.rest;

import com.promethea.atlas.waypoint.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webtestclient.autoconfigure.AutoConfigureWebTestClient;
import org.springframework.context.annotation.Import;
import org.springframework.test.web.reactive.server.WebTestClient;

/** La guía con la configuración real de {@code application.properties}. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
            "waypoint.ingesta.traccar-secreto=secreto-que-no-debe-salir",
            "WAYPOINT_GPS_GATEWAY_HOST=gps.ejemplo.com",
            "WAYPOINT_GPS_MARCAS_ABIERTAS=teltonika,concox,coban,sinotrack,queclink,suntech,"
                    + "meitrack,ruptela"
        })
@AutoConfigureWebTestClient
class GuiaDeConexionControllerTests {

    @Autowired WebTestClient client;

    @Test
    void devuelveElServidorYLosPuertosDeCadaMarcaSinElSecreto() {
        client.get()
                .uri("/gps-devices/connection-guide")
                .exchange()
                .expectStatus()
                .isOk()
                .expectBody()
                .json(
                        """
                        {"phoneUrlBase":"","gateway":{"host":"gps.ejemplo.com","enabled":true,
                        "brands":[
                        {"code":"teltonika","name":"Teltonika","protocol":"teltonika","port":5027},
                        {"code":"concox","name":"Concox / Jimi","protocol":"gt06","port":5023},
                        {"code":"coban","name":"Coban","protocol":"gps103","port":5001},
                        {"code":"sinotrack","name":"Sinotrack","protocol":"h02","port":5013},
                        {"code":"queclink","name":"Queclink","protocol":"gl200","port":5004},
                        {"code":"suntech","name":"Suntech","protocol":"suntech","port":5011},
                        {"code":"meitrack","name":"Meitrack","protocol":"meitrack","port":5020},
                        {"code":"ruptela","name":"Ruptela","protocol":"ruptela","port":5046}
                        ]}}
                        """,
                        org.springframework.test.json.JsonCompareMode.STRICT);
    }
}
