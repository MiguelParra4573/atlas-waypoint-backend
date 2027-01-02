package com.promethea.atlas.waypoint.delivery.application;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.verifyNoMoreInteractions;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import com.promethea.atlas.waypoint.delivery.application.Revision.Estado;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore.Coordenada;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore.JornadaVigente;
import com.promethea.atlas.waypoint.delivery.application.WorkdayStore.UltimoIntento;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryStatus;
import com.promethea.atlas.waypoint.delivery.domain.DistributionCenter;
import com.promethea.atlas.waypoint.delivery.domain.InvalidDeliveryOriginException;
import com.promethea.atlas.waypoint.delivery.domain.PackageListTooLargeException;
import com.promethea.atlas.waypoint.delivery.domain.WorkdayStatus;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import com.promethea.atlas.waypoint.place.application.AddressLocation;
import com.promethea.atlas.waypoint.place.application.AddressLookup;
import com.promethea.atlas.waypoint.place.application.AddressMatch;
import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

/** Las reglas de la revisión de la lista (P23), sin base de datos y con el reloj fijo. */
class RevisionDePaquetesTests {

    /** El lunes 4 de enero a las 23:00 en Quito, ya martes 5 en UTC. */
    private static final Clock RELOJ =
            Clock.fixed(Instant.parse("2027-01-05T04:00:00Z"), ZoneOffset.UTC);

    private static final String LUNES = "2027-01-04";
    private static final UUID CENTRO = UUID.randomUUID();
    private static final UUID CAMION = UUID.randomUUID();
    private static final UUID SIN_LIMITE = UUID.randomUUID();

    private final DistributionCenterStore centros = mock();
    private final WorkScheduleStore horarios = mock();
    private final FleetVehicles vehiculos = mock();
    private final WorkdayStore jornadas = mock();
    private final AddressLookup direcciones = mock();

    private final List<UltimoIntento> usados = new ArrayList<>();
    private final List<JornadaVigente> vigentes = new ArrayList<>();

    private final RevisionDePaquetes revision =
            new RevisionDePaquetes(
                    centros,
                    new WorkScheduleService(horarios, centros),
                    vehiculos,
                    jornadas,
                    direcciones,
                    RELOJ);

    @BeforeEach
    void preparar() {
        centro(true);
        lenient().when(horarios.vigente(CENTRO)).thenReturn(Mono.empty());
        lenient()
                .when(vehiculos.elegibles())
                .thenReturn(
                        Flux.just(
                                vehiculo(CAMION, "PBA-1234", "IDLE", 1000),
                                vehiculo(SIN_LIMITE, "PBB-1234", "ACTIVE", null),
                                vehiculo(UUID.randomUUID(), "PBC-1234", "MAINTENANCE", 1000)));
        lenient()
                .when(jornadas.ultimosIntentos(anyCollection()))
                .thenAnswer(llamada -> Flux.fromIterable(usados));
        lenient()
                .when(jornadas.vigentes(anyCollection(), anyCollection()))
                .thenAnswer(llamada -> Flux.fromIterable(vigentes));
        lenient()
                .when(direcciones.buscar(any()))
                .thenAnswer(
                        llamada ->
                                Mono.just(
                                        llamada.<List<String>>getArgument(0).stream()
                                                .map(RevisionDePaquetesTests::hallar)
                                                .toList()));
    }

    private void centro(boolean activo) {
        var centro =
                DistributionCenter.nuevo("Norte", BigDecimal.ONE, BigDecimal.ONE, null)
                        .conActivo(activo);
        lenient().when(centros.buscarPorId(CENTRO)).thenReturn(Mono.just(centro));
    }

    private static VehiculoElegible vehiculo(
            UUID id, String placa, String estado, @Nullable Integer capacidad) {
        return new VehiculoElegible(
                id, placa, "TRUCK", "Camión", estado, capacidad, !"MAINTENANCE".equals(estado));
    }

    /** "dudosa" da dos candidatos, "perdida" ninguno y lo demás un punto propio. */
    private static AddressMatch hallar(String texto) {
        if (texto.startsWith("perdida")) {
            return new AddressMatch(texto, AddressMatch.Status.NOT_FOUND, null, List.of());
        }
        if (texto.startsWith("dudosa")) {
            return new AddressMatch(
                    texto,
                    AddressMatch.Status.AMBIGUOUS,
                    null,
                    List.of(
                            new AddressLocation(-0.18, -78.48, "Una"),
                            new AddressLocation(-0.19, -78.48, "Otra")));
        }
        return new AddressMatch(
                texto,
                AddressMatch.Status.RESOLVED,
                new AddressLocation(-0.2, -78.5, texto + ", Iñaquito"),
                List.of());
    }

    /** Una fila correcta, a la que cada prueba le cambia un dato. */
    private static final class Fila {
        @Nullable String date = LUNES;
        @Nullable String plate = "PBA-1234";
        @Nullable String code = "PKG-1";
        @Nullable String recipient = "Ana Pérez";
        @Nullable String address = "Av. Amazonas N34-120";
        @Nullable String cargoKg = "10";
        @Nullable String windowStart;
        @Nullable String windowEnd;
        @Nullable String lat;
        @Nullable String lon;

        FilaPegada pegada() {
            return new FilaPegada(
                    date,
                    plate,
                    code,
                    recipient,
                    address,
                    cargoKg,
                    windowStart,
                    windowEnd,
                    lat,
                    lon);
        }
    }

    private static Fila fila(String codigo) {
        var fila = new Fila();
        fila.code = codigo;
        return fila;
    }

    private Revision revisar(Fila... filas) {
        return revisar(List.of(filas));
    }

    private Revision revisar(List<Fila> filas) {
        return revision.revisar(CENTRO, filas.stream().map(Fila::pegada).toList()).block();
    }

    private static List<String> campos(Revision.Fila fila) {
        return fila.errores().stream().map(ErrorDeCampo::field).toList();
    }

    private void soloError(Fila mala, String campo, String mensaje) {
        Revision.Fila resultado = revisar(mala).filas().get(0);
        assertThat(resultado.estado()).isEqualTo(Estado.ERROR);
        assertThat(resultado.errores())
                .extracting(ErrorDeCampo::field, ErrorDeCampo::message)
                .singleElement()
                .satisfies(
                        error -> {
                            assertThat(error.toList().get(0)).isEqualTo(campo);
                            assertThat((String) error.toList().get(1)).contains(mensaje);
                        });
        assertThat(resultado.paquete()).isNull();
    }

    @Test
    void unaFilaCorrectaSaleOkConElHorarioDelDiaComoFranja() {
        Fila fila = fila("PKG-1");
        fila.plate = " pba-1234 ";

        Revision.Fila resultado = revisar(fila).filas().get(0);

        assertThat(resultado.estado()).isEqualTo(Estado.OK);
        assertThat(resultado.errores()).isEmpty();
        assertThat(resultado.ubicacion().lat()).isEqualByComparingTo("-0.2");
        assertThat(resultado.paquete().vehicleId()).isEqualTo(CAMION);
        assertThat(resultado.paquete().windowStart())
                .isEqualTo(OffsetDateTime.parse("2027-01-04T08:00-05:00"));
        assertThat(resultado.paquete().windowEnd())
                .isEqualTo(OffsetDateTime.parse("2027-01-04T18:00-05:00"));
    }

    @ParameterizedTest
    @CsvSource({
        "'',Indica la fecha",
        "04/01/2027,AAAA-MM-DD",
        "2027-02-30,no existe en el calendario",
        "2027-01-03,ya pasó",
        "2027-01-12,hasta 7 días",
        "2027-01-09,no es laborable"
    })
    void laFechaMalaEsUnErrorDeSuFila(String fecha, String mensaje) {
        Fila fila = fila("PKG-1");
        fila.date = fecha;

        soloError(fila, "date", mensaje);
    }

    @Test
    void sePlanificaHastaSieteDiasYUnFeriadoNoBloquea() {
        Fila fila = fila("PKG-1");
        fila.date = "2027-01-11";
        assertThat(revisar(fila).filas().get(0).estado()).isEqualTo(Estado.OK);

        var enCarnaval =
                new RevisionDePaquetes(
                        centros,
                        new WorkScheduleService(horarios, centros),
                        vehiculos,
                        jornadas,
                        direcciones,
                        Clock.fixed(Instant.parse("2027-02-05T15:00:00Z"), ZoneOffset.UTC));
        fila.date = "2027-02-08";
        assertThat(
                        enCarnaval
                                .revisar(CENTRO, List.of(fila.pegada()))
                                .block()
                                .filas()
                                .get(0)
                                .estado())
                .isEqualTo(Estado.OK);
    }

    /** Criterio 9 de P23. */
    @Test
    void unaListaDeLunesAViernesDaUnaCargaPorDiaYLaFilaAOchoDiasSeRechaza() {
        List<Fila> filas =
                IntStream.range(4, 9)
                        .mapToObj(
                                dia -> {
                                    Fila fila = fila("PKG-" + dia);
                                    fila.date = "2027-01-0" + dia;
                                    return fila;
                                })
                        .collect(java.util.stream.Collectors.toList());
        Fila aOchoDias = fila("PKG-12");
        aOchoDias.date = "2027-01-12";
        filas.add(aOchoDias);

        Revision resultado = revisar(filas);

        assertThat(resultado.filas().subList(0, 5))
                .extracting(Revision.Fila::estado)
                .containsOnly(Estado.OK);
        assertThat(campos(resultado.filas().get(5))).containsExactly("date");
        assertThat(resultado.cargas())
                .extracting(Revision.CargaDelDia::date)
                .containsExactly(
                        LocalDate.parse("2027-01-04"),
                        LocalDate.parse("2027-01-05"),
                        LocalDate.parse("2027-01-06"),
                        LocalDate.parse("2027-01-07"),
                        LocalDate.parse("2027-01-08"));
    }

    @ParameterizedTest
    @CsvSource({
        "'',Indica la placa",
        "XX-1,usa ABC-123",
        "PBZ-9999,No hay ningún vehículo",
        "PBC-1234,no está operativo"
    })
    void laPlacaTieneQueSerDeUnVehiculoOperativo(String placa, String mensaje) {
        Fila fila = fila("PKG-1");
        fila.plate = placa;

        soloError(fila, "plate", mensaje);
    }

    @Test
    void elCodigoEsObligatorioCortoYUnico() {
        soloError(fila(" "), "code", "Indica el código");
        soloError(fila("x".repeat(61)), "code", "más de 60");

        Revision resultado = revisar(fila("REP"), fila("OTRO"), fila(" REP "));

        assertThat(resultado.filas())
                .extracting(Revision.Fila::estado)
                .containsExactly(Estado.ERROR, Estado.OK, Estado.ERROR);
        assertThat(resultado.filas().get(0).errores().get(0).message()).contains("repetido");
    }

    @Test
    void unCodigoYaUsadoAvisaYElNoEntregadoSeReprograma() {
        usados.add(new UltimoIntento("EN-CURSO", DeliveryStatus.PENDING, false));
        usados.add(new UltimoIntento("FALLIDO", DeliveryStatus.NOT_DELIVERED, false));

        soloError(fila("EN-CURSO"), "code", "Ya hay un paquete");
        soloError(fila("FALLIDO"), "code", "reprográmalo");
    }

    @Test
    void destinatarioYDireccionSonObligatoriosYTienenTope() {
        Fila sinNombre = fila("1");
        sinNombre.recipient = null;
        soloError(sinNombre, "recipient", "Indica el destinatario");
        sinNombre.recipient = "x".repeat(151);
        soloError(sinNombre, "recipient", "más de 150");

        Fila sinDireccion = fila("2");
        sinDireccion.address = "  ";
        soloError(sinDireccion, "address", "Indica la dirección");
        sinDireccion.address = "x".repeat(201);
        soloError(sinDireccion, "address", "más de 200");

        Fila conNulo = fila("PKG\u0000");
        soloError(conNulo, "code", "caracteres");
    }

    @ParameterizedTest
    @CsvSource({
        "'',Indica el peso",
        "diez,número entero",
        "'12,5',número entero",
        "12.5,número entero",
        "0,mayor que cero",
        "-3,mayor que cero",
        "1e9,no puede superar",
        "1e-999999999,número entero"
    })
    void elPesoEsUnEnteroDeKilosMayorQueCero(String peso, String mensaje) {
        Fila fila = fila("PKG-1");
        fila.cargoKg = peso;

        soloError(fila, "cargoKg", mensaje);
    }

    @ParameterizedTest
    @CsvSource({
        "09:00,'',windowEnd,las dos horas",
        "'',09:00,windowStart,las dos horas",
        "9am,10:00,windowStart,HH:mm",
        "09:00,25:00,windowEnd,HH:mm",
        "10:00,10:00,windowEnd,después de empezar",
        "07:00,10:00,windowStart,antes del horario laboral",
        "17:00,19:00,windowEnd,después del horario laboral"
    })
    void laFranjaVaEnteraEnOrdenYDentroDelHorario(
            String desde, String hasta, String campo, String mensaje) {
        Fila fila = fila("PKG-1");
        fila.windowStart = desde;
        fila.windowEnd = hasta;

        soloError(fila, campo, mensaje);
    }

    @Test
    void laFranjaPegadaSeRespeta() {
        Fila fila = fila("PKG-1");
        fila.windowStart = "09:30";
        fila.windowEnd = "11:00";

        assertThat(revisar(fila).filas().get(0).paquete().windowStart())
                .isEqualTo(OffsetDateTime.parse("2027-01-04T09:30-05:00"));
    }

    @ParameterizedTest
    @CsvSource({
        "-0.18,'',lon,juntas",
        "'',-78.48,lat,juntas",
        "'-0,18',-78.48,lat,punto decimal",
        "4.6,-78.48,lat,fuera de Ecuador",
        "-0.18,-70,lon,fuera de Ecuador"
    })
    void lasCoordenadasVanJuntasYEnEcuador(String lat, String lon, String campo, String mensaje) {
        Fila fila = fila("PKG-1");
        fila.lat = lat;
        fila.lon = lon;

        soloError(fila, campo, mensaje);
    }

    /** Criterio 4 de P23: sin ubicación la fila no está lista hasta marcarla en el mapa. */
    @Test
    void unaDireccionSinUbicarQuedaPorResolverHastaQueSeMarca() {
        Fila perdida = fila("1");
        perdida.address = "perdida";
        Fila dudosa = fila("2");
        dudosa.address = "dudosa";

        Revision resultado = revisar(perdida, dudosa);

        assertThat(resultado.filas())
                .extracting(Revision.Fila::estado)
                .containsOnly(Estado.UNRESOLVED);
        assertThat(resultado.filas().get(0).candidatos()).isEmpty();
        assertThat(resultado.filas().get(1).candidatos()).hasSize(2);
        assertThat(resultado.filas().get(1).paquete()).isNull();

        perdida.lat = "-0.1234567";
        perdida.lon = "-78.48";
        Revision.Fila marcada = revisar(perdida).filas().get(0);

        assertThat(marcada.estado()).isEqualTo(Estado.OK);
        assertThat(marcada.ubicacion())
                .extracting(Revision.Punto::lat, Revision.Punto::texto)
                .containsExactly(new BigDecimal("-0.123457"), "perdida");
        verify(direcciones).buscar(List.of());
    }

    @Test
    void variasFilasMalasDanTodosSusErroresSinTaparALasBuenas() {
        Fila todoMal = new Fila();
        todoMal.date = "ayer";
        todoMal.plate = null;
        todoMal.code = null;
        todoMal.recipient = null;
        todoMal.address = null;
        todoMal.cargoKg = "x";
        todoMal.windowStart = "x";
        todoMal.windowEnd = "y";
        todoMal.lat = "x";
        todoMal.lon = "y";
        Fila otraMala = fila("B");
        otraMala.date = "2027-13-01";
        otraMala.cargoKg = "-1";

        Revision resultado = revisar(todoMal, fila("A"), otraMala);

        assertThat(campos(resultado.filas().get(0)))
                .containsExactly(
                        "date",
                        "plate",
                        "code",
                        "recipient",
                        "address",
                        "cargoKg",
                        "windowStart",
                        "windowEnd",
                        "lat",
                        "lon");
        assertThat(resultado.filas().get(1).estado()).isEqualTo(Estado.OK);
        assertThat(campos(resultado.filas().get(2))).containsExactly("date", "cargoKg");
    }

    @Test
    void elPesoDelDiaSeComparaConLaCapacidad() {
        Fila pesada = fila("1");
        pesada.cargoKg = "600";
        Fila otra = fila("2");
        otra.cargoKg = "600";
        Fila sinLimite = fila("3");
        sinLimite.plate = "PBB-1234";
        sinLimite.cargoKg = "9000";

        Revision resultado = revisar(pesada, otra, sinLimite);

        assertThat(resultado.filas()).extracting(Revision.Fila::estado).containsOnly(Estado.OK);
        assertThat(resultado.cargas())
                .extracting(
                        Revision.CargaDelDia::plate,
                        Revision.CargaDelDia::totalKg,
                        Revision.CargaDelDia::capacityKg,
                        Revision.CargaDelDia::excessKg)
                .containsExactly(
                        tuple("PBA-1234", 1200, 1000, 200), tuple("PBB-1234", 9000, null, 0));
    }

    @Test
    void aUnBorradorSeLeSumaYOtraJornadaVigenteEsError() {
        var borrador = jornada(CAMION, WorkdayStatus.DRAFT, 700, List.of());
        vigentes.add(borrador);
        var confirmada = jornada(SIN_LIMITE, WorkdayStatus.CONFIRMED, 50, List.of());
        vigentes.add(confirmada);
        Fila suma = fila("1");
        suma.cargoKg = "400";
        Fila choca = fila("2");
        choca.plate = "PBB-1234";

        Revision resultado = revisar(suma, choca);

        assertThat(resultado.filas().get(0).estado()).isEqualTo(Estado.OK);
        assertThat(campos(resultado.filas().get(1))).containsExactly("plate");
        assertThat(resultado.filas().get(1).errores().get(0).message()).contains("confirmada");
        assertThat(resultado.cargas())
                .extracting(
                        Revision.CargaDelDia::totalKg,
                        Revision.CargaDelDia::excessKg,
                        Revision.CargaDelDia::existingWorkdayId)
                .containsExactly(tuple(1100, 100, borrador.id()), tuple(10, 0, confirmada.id()));
    }

    @Test
    void masDe50UbicacionesNoCabenEnUnDiaYLaRepetidaCuentaUnaVez() {
        vigentes.add(
                jornada(
                        CAMION,
                        WorkdayStatus.DRAFT,
                        10,
                        List.of(punto("-0.100000"), punto("-0.101000"))));
        // 2 del borrador y 48 nuevas llenan el día.
        List<Fila> filas = new ArrayList<>();
        for (int i = 0; i < 48; i++) {
            filas.add(marcada("N" + i, "-0.2" + (100 + i)));
        }
        filas.add(marcada("DE-MAS", "-0.300000"));
        filas.add(marcada("REPETIDA", "-0.2100"));
        filas.add(marcada("DEL-BORRADOR", "-0.1"));
        Fila sinUbicar = fila("SIN-UBICAR");
        sinUbicar.address = "perdida";
        filas.add(sinUbicar);

        Revision resultado = revisar(filas);

        assertThat(IntStream.range(0, filas.size()))
                .filteredOn(i -> !resultado.filas().get(i).errores().isEmpty())
                .containsExactly(48, 51);
        assertThat(resultado.filas().get(48).errores().get(0).message()).contains("50 paradas");
    }

    @Test
    void con500FilasLeeLaBaseTantasVecesComoConUna() {
        List<Fila> filas = IntStream.range(0, 500).mapToObj(i -> fila("PKG-" + i)).toList();

        assertThat(revisar(filas).filas()).hasSize(500);

        verify(centros).buscarPorId(CENTRO);
        verify(horarios).vigente(CENTRO);
        verify(vehiculos).elegibles();
        verify(jornadas).ultimosIntentos(anyCollection());
        verify(jornadas).vigentes(anyCollection(), anyCollection());
        verify(direcciones).buscar(any());
        verifyNoMoreInteractions(centros, horarios, vehiculos, jornadas, direcciones);
    }

    @Test
    void con501FilasNoMiraNada() {
        List<Fila> filas = IntStream.range(0, 501).mapToObj(i -> fila("PKG-" + i)).toList();

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> revisar(filas))
                .isInstanceOf(PackageListTooLargeException.class)
                .hasMessageContaining("500");
        verifyNoInteractions(vehiculos, jornadas, direcciones);
    }

    @Test
    void unCentroDadoDeBajaNoSirve() {
        centro(false);

        org.assertj.core.api.Assertions.assertThatThrownBy(() -> revisar(fila("1")))
                .isInstanceOf(InvalidDeliveryOriginException.class);
    }

    private static Fila marcada(String codigo, String lat) {
        Fila fila = fila(codigo);
        fila.lat = lat;
        fila.lon = "-78.5";
        return fila;
    }

    private static Coordenada punto(String lat) {
        return new Coordenada(new BigDecimal(lat), new BigDecimal("-78.500000"));
    }

    private static JornadaVigente jornada(
            UUID vehiculo, WorkdayStatus estado, int kilos, List<Coordenada> paradas) {
        return new JornadaVigente(
                UUID.randomUUID(),
                vehiculo,
                LocalDate.parse(LUNES),
                CENTRO,
                "Norte",
                estado,
                kilos,
                paradas);
    }
}
