package com.promethea.atlas.waypoint.delivery.infrastructure.osrm;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import com.promethea.atlas.waypoint.delivery.application.MotorDeRutasException;
import com.promethea.atlas.waypoint.delivery.domain.Coordenada;
import com.promethea.atlas.waypoint.delivery.domain.FalloDeRuta.Motivo;
import com.promethea.atlas.waypoint.delivery.domain.Tramo;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.reactivestreams.Publisher;
import reactor.core.publisher.Mono;
import reactor.netty.DisposableServer;
import reactor.netty.http.server.HttpServer;
import reactor.netty.http.server.HttpServerRequest;
import reactor.netty.http.server.HttpServerResponse;
import reactor.test.StepVerifier;

/**
 * El adaptador contra un servidor HTTP falso. Las respuestas son las de OSRM 26.11.0 sobre el mapa
 * de Quito, recortadas.
 */
class MotorDeRutasOsrmTests {

    private static final List<Coordenada> DOS_PUNTOS =
            List.of(new Coordenada(-0.1807, -78.4878), new Coordenada(-0.19, -78.48));

    private static final List<Coordenada> IDA_Y_VUELTA =
            List.of(
                    new Coordenada(-0.1807, -78.4878),
                    new Coordenada(-0.1809, -78.4865),
                    new Coordenada(-0.1807, -78.4878));

    private static final String TABLA =
            """
            {"code":"Ok",
             "destinations":[{"distance":5.416038902,"name":"","location":[-78.487848,-0.180692]},
               {"distance":50.74582423,"name":"","location":[-78.48044,-0.18988]}],
             "durations":[[0,465],[475.5,0]],
             "sources":[{"distance":5.416038902,"name":"","location":[-78.487848,-0.180692]},
               {"distance":50.74582423,"name":"","location":[-78.48044,-0.18988]}]}
            """;

    private static final String RUTA =
            """
            {"code":"Ok","routes":[{"legs":[
              {"steps":[
                {"geometry":{"coordinates":[[-78.487848,-0.180692],[-78.487639,-0.180603]],
                   "type":"LineString"},
                 "maneuver":{"type":"depart"},"name":"","mode":"driving","duration":16.5,
                 "distance":52},
                {"geometry":{"coordinates":[[-78.487639,-0.180603],[-78.486536,-0.180894]],
                   "type":"LineString"},
                 "maneuver":{"type":"turn"},"name":"Juan Pablo Sanz","mode":"driving",
                 "duration":101.2,"distance":190.4},
                {"geometry":{"coordinates":[[-78.486536,-0.180894],[-78.486536,-0.180894]],
                   "type":"LineString"},
                 "maneuver":{"type":"arrive"},"name":"","mode":"driving","duration":0,"distance":0}
              ],"weight":117.7,"summary":"","duration":117.7,"distance":242.4},
              {"steps":[
                {"geometry":{"coordinates":[[-78.486536,-0.180894],[-78.487848,-0.180692]],
                   "type":"LineString"},
                 "maneuver":{"type":"depart"},"name":"","mode":"driving","duration":123.6,
                 "distance":355.8}
              ],"weight":123.6,"summary":"","duration":123.6,"distance":355.8}
            ],"weight_name":"routability","weight":241.3,"duration":241.3,"distance":598.2}],
            "waypoints":[{"distance":5.416038902,"name":"","location":[-78.487848,-0.180692]},
              {"distance":4.062029175,"name":"","location":[-78.486536,-0.180894]},
              {"distance":5.416038902,"name":"","location":[-78.487848,-0.180692]}]}
            """;

    private final List<String> pedidas = new CopyOnWriteArrayList<>();

    private DisposableServer servidor;

    @AfterEach
    void apagar() {
        if (servidor != null) {
            servidor.disposeNow();
        }
    }

    @Test
    void lee_la_tabla_de_tiempos_y_pide_longitud_antes_que_latitud() {
        MotorDeRutasOsrm motor = contra(200, TABLA);

        StepVerifier.create(motor.tiempos(DOS_PUNTOS))
                .assertNext(
                        tiempos ->
                                assertThat(tiempos)
                                        .isDeepEqualTo(new double[][] {{0, 465}, {475.5, 0}}))
                .verifyComplete();
        assertThat(pedidas)
                .singleElement()
                .asString()
                .startsWith(
                        "/table/v1/driving/-78.487800,-0.180700;-78.480000,-0.190000?"
                                + "annotations=duration");
    }

    @Test
    void lee_un_tramo_por_cada_par_de_puntos_con_su_trazo() {
        MotorDeRutasOsrm motor = contra(200, RUTA);

        StepVerifier.create(motor.trazar(IDA_Y_VUELTA))
                .assertNext(
                        tramos -> {
                            assertThat(tramos)
                                    .extracting(Tramo::metros, Tramo::segundos)
                                    .containsExactly(tuple(242, 118), tuple(356, 124));
                            assertThat(decodificar(tramos.get(0).polilinea()))
                                    .containsExactly(
                                            "-18069,-7848785",
                                            "-18060,-7848764",
                                            "-18089,-7848654");
                        })
                .verifyComplete();
        assertThat(pedidas).singleElement().asString().contains("continue_straight=false");
    }

    @Test
    void la_polilinea_es_la_del_formato_publicado() {
        // El ejemplo de la documentación del formato, en GeoJSON.
        String codificada =
                Polilinea.codificar(
                        List.of(
                                List.of(-120.2, 38.5),
                                List.of(-120.95, 40.7),
                                List.of(-126.453, 43.252)));

        assertThat(codificada).isEqualTo("_p~iF~ps|U_ulLnnqC_mqNvxq`@");
    }

    @Test
    void un_punto_lejos_de_cualquier_calle_se_dice_cual_es() {
        MotorDeRutasOsrm motor = contra(200, TABLA.replace("50.74582423", "1246112.366"));

        fallaCon(motor.tiempos(DOS_PUNTOS), Motivo.PUNTO_SIN_CALLE, List.of(1));
    }

    @Test
    void no_segment_es_un_punto_sin_calle() {
        MotorDeRutasOsrm motor =
                contra(
                        400,
                        """
                        {"message":"Could not find a matching segment for coordinate 1",
                         "code":"NoSegment"}
                        """);

        fallaCon(motor.tiempos(DOS_PUNTOS), Motivo.PUNTO_SIN_CALLE, List.of());
        assertThat(pedidas).hasSize(1);
    }

    @Test
    void no_route_es_que_no_hay_como_llegar() {
        MotorDeRutasOsrm motor =
                contra(
                        400,
                        "{\"message\":\"Impossible route between points\",\"code\":\"NoRoute\"}");

        fallaCon(motor.trazar(IDA_Y_VUELTA), Motivo.SIN_RUTA, List.of());
        assertThat(pedidas).hasSize(1);
    }

    @Test
    void un_hueco_en_la_tabla_es_que_no_hay_como_llegar() {
        MotorDeRutasOsrm motor = contra(200, TABLA.replace("[475.5,0]", "[null,0]"));

        fallaCon(motor.tiempos(DOS_PUNTOS), Motivo.SIN_RUTA, List.of(1));
    }

    @Test
    void un_500_se_reintenta_una_vez() {
        MotorDeRutasOsrm motor = contra(500, "error");

        fallaCon(motor.tiempos(DOS_PUNTOS), Motivo.MOTOR_NO_DISPONIBLE, List.of());
        assertThat(pedidas).hasSize(2);
    }

    @Test
    void si_el_reintento_responde_no_hay_fallo() {
        arrancar(
                (peticion, respuesta) ->
                        pedidas.size() == 1
                                ? respuesta.status(503).send()
                                : respuesta
                                        .header("Content-Type", "application/json")
                                        .sendString(Mono.just(TABLA)));

        StepVerifier.create(adaptador(servidor.port()).tiempos(DOS_PUNTOS))
                .expectNextCount(1)
                .verifyComplete();
        assertThat(pedidas).hasSize(2);
    }

    @Test
    void si_tarda_mas_de_lo_configurado_se_da_por_no_disponible() {
        arrancar((peticion, respuesta) -> Mono.never());

        fallaCon(
                adaptador(servidor.port()).tiempos(DOS_PUNTOS),
                Motivo.MOTOR_NO_DISPONIBLE,
                List.of());
        assertThat(pedidas).hasSize(2);
    }

    @Test
    void si_esta_apagado_se_da_por_no_disponible() {
        arrancar((peticion, respuesta) -> Mono.never());
        int puertoLibre = servidor.port();
        servidor.disposeNow();

        fallaCon(adaptador(puertoLibre).tiempos(DOS_PUNTOS), Motivo.MOTOR_NO_DISPONIBLE, List.of());
    }

    @Test
    void una_respuesta_inesperada_se_da_por_no_disponible() {
        for (String cuerpo :
                List.of(
                        "<html>no soy OSRM</html>",
                        "{}",
                        "{\"code\":\"Ok\"}",
                        "{\"code\":\"Ok\",\"durations\":[[0]],\"sources\":[]}",
                        "{\"code\":\"TooBig\"}",
                        "")) {
            MotorDeRutasOsrm motor = contra(200, cuerpo);

            fallaCon(motor.tiempos(DOS_PUNTOS), Motivo.MOTOR_NO_DISPONIBLE, List.of());
            apagar();
        }
    }

    private static void fallaCon(Mono<?> llamada, Motivo motivo, List<Integer> puntos) {
        StepVerifier.create(llamada)
                .expectErrorSatisfies(
                        error -> {
                            assertThat(error).isInstanceOf(MotorDeRutasException.class);
                            var fallo = (MotorDeRutasException) error;
                            assertThat(fallo.motivo()).isEqualTo(motivo);
                            assertThat(fallo.puntos()).isEqualTo(puntos);
                        })
                .verify(Duration.ofSeconds(10));
    }

    private MotorDeRutasOsrm contra(int estado, String cuerpo) {
        arrancar(
                (peticion, respuesta) ->
                        respuesta
                                .status(estado)
                                .header("Content-Type", "application/json")
                                .sendString(Mono.just(cuerpo)));
        return adaptador(servidor.port());
    }

    private void arrancar(Manejador manejador) {
        servidor =
                HttpServer.create()
                        .host("127.0.0.1")
                        .port(0)
                        .handle(
                                (peticion, respuesta) -> {
                                    pedidas.add(peticion.uri());
                                    return manejador.responder(peticion, respuesta);
                                })
                        .bindNow();
    }

    private static MotorDeRutasOsrm adaptador(int puerto) {
        return new MotorDeRutasOsrm(
                new OsrmProperties("http://127.0.0.1:" + puerto, Duration.ofMillis(500), 500));
    }

    private interface Manejador {
        Publisher<Void> responder(HttpServerRequest peticion, HttpServerResponse respuesta);
    }

    private static List<String> decodificar(String polilinea) {
        List<String> puntos = new ArrayList<>();
        long lat = 0;
        long lon = 0;
        int[] posicion = {0};
        while (posicion[0] < polilinea.length()) {
            lat += leer(polilinea, posicion);
            lon += leer(polilinea, posicion);
            puntos.add(lat + "," + lon);
        }
        return puntos;
    }

    private static long leer(String polilinea, int[] posicion) {
        long valor = 0;
        int corrimiento = 0;
        int trozo;
        do {
            trozo = polilinea.charAt(posicion[0]++) - 63;
            valor |= (long) (trozo & 0x1f) << corrimiento;
            corrimiento += 5;
        } while (trozo >= 0x20);
        return (valor & 1) != 0 ? ~(valor >> 1) : valor >> 1;
    }
}
