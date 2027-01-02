package com.promethea.atlas.waypoint.delivery.application;

import com.promethea.atlas.waypoint.common.ValidacionMultipleException.ErrorDeCampo;
import com.promethea.atlas.waypoint.common.validacion.CoordenadasEcuador;
import com.promethea.atlas.waypoint.common.validacion.Placas;
import com.promethea.atlas.waypoint.delivery.domain.DeliveryWindowTemplate;
import com.promethea.atlas.waypoint.delivery.domain.WorkSchedule;
import com.promethea.atlas.waypoint.fleet.application.VehiculoElegible;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.DoublePredicate;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Una fila mientras se revisa. Al crearla se leen sus campos y quedan los errores que se ven sin
 * mirar la base ni las otras filas; lo demás lo añade {@link RevisionDePaquetes}. Un campo con
 * error queda nulo.
 */
final class FilaEnRevision {

    static final int DIAS_ADELANTE = 7;

    private static final int CARGA_MAXIMA_KG = 100_000;
    private static final int LARGO_DE_NUMERO = 30;
    private static final Pattern FECHA = Pattern.compile("\\d{4}-\\d{2}-\\d{2}");
    private static final Pattern HORA = Pattern.compile("([01]\\d|2[0-3]):[0-5]\\d");

    /** Lo pegado desde Excel trae saltos de línea y espacios duros. */
    private static final Pattern BLANCOS = Pattern.compile("[\\s\\u00A0]+");

    final List<ErrorDeCampo> errores = new ArrayList<>();
    final @Nullable LocalDate fecha;
    final @Nullable String placa;
    final @Nullable String codigo;
    final @Nullable String destinatario;
    final @Nullable String direccion;
    final @Nullable Integer cargaKg;

    /** Falso si la fila trae latitud o longitud, aunque estén mal: manda lo que se marcó. */
    final boolean buscarDireccion;

    private @Nullable OffsetDateTime inicio;
    private @Nullable OffsetDateTime fin;

    @Nullable VehiculoElegible vehiculo;
    Revision.@Nullable Punto ubicacion;
    List<Revision.Punto> candidatos = List.of();

    FilaEnRevision(FilaPegada pegada, LocalDate hoy, WorkSchedule horario) {
        String dia = limpio(pegada.date());
        if (dia.isEmpty()) {
            error("date", "Indica la fecha.");
        }
        fecha = dia.isEmpty() ? null : fecha(dia, hoy, horario);
        String escrita = Placas.normalizar(limpio(pegada.plate()));
        if (escrita.isEmpty()) {
            error("plate", "Indica la placa.");
        }
        placa = escrita.isEmpty() ? null : escrita;
        codigo = texto("code", pegada.code(), 60, "Indica el código del paquete.", "El código");
        destinatario =
                texto(
                        "recipient",
                        pegada.recipient(),
                        150,
                        "Indica el destinatario.",
                        "El destinatario");
        direccion = texto("address", pegada.address(), 200, "Indica la dirección.", "La dirección");
        cargaKg = carga(limpio(pegada.cargoKg()));
        franja(limpio(pegada.windowStart()), limpio(pegada.windowEnd()), horario);
        String lat = limpio(pegada.lat());
        String lon = limpio(pegada.lon());
        buscarDireccion = lat.isEmpty() && lon.isEmpty() && direccion != null;
        if (!lat.isEmpty() || !lon.isEmpty()) {
            punto(lat, lon);
        }
    }

    void error(String campo, String mensaje) {
        errores.add(new ErrorDeCampo(campo, mensaje));
    }

    Revision.Fila resultado() {
        Revision.Estado estado =
                !errores.isEmpty()
                        ? Revision.Estado.ERROR
                        : ubicacion == null ? Revision.Estado.UNRESOLVED : Revision.Estado.OK;
        return new Revision.Fila(
                estado,
                List.copyOf(errores),
                ubicacion,
                candidatos,
                estado == Revision.Estado.OK ? paquete() : null);
    }

    /** Solo en una fila sin errores y con ubicación: ahí ningún campo es nulo. */
    private Revision.Paquete paquete() {
        return new Revision.Paquete(
                Objects.requireNonNull(vehiculo).id(),
                Objects.requireNonNull(fecha),
                Objects.requireNonNull(codigo),
                Objects.requireNonNull(destinatario),
                Objects.requireNonNull(direccion),
                Objects.requireNonNull(cargaKg),
                Objects.requireNonNull(inicio),
                Objects.requireNonNull(fin));
    }

    static Revision.Punto punto(double lat, double lon, String texto) {
        return new Revision.Punto(seisDecimales(lat), seisDecimales(lon), texto);
    }

    private static BigDecimal seisDecimales(double grados) {
        return BigDecimal.valueOf(grados).setScale(6, RoundingMode.HALF_UP);
    }

    private static String limpio(@Nullable String valor) {
        return valor == null ? "" : BLANCOS.matcher(valor).replaceAll(" ").strip();
    }

    private @Nullable String texto(
            String campo, @Nullable String valor, int maximo, String obligatorio, String nombre) {
        String texto = limpio(valor);
        if (texto.isEmpty()) {
            error(campo, obligatorio);
            return null;
        }
        if (texto.length() > maximo) {
            error(campo, nombre + " no puede tener más de " + maximo + " caracteres.");
            return null;
        }
        // Un carácter nulo haría fallar la consulta de toda la lista.
        if (texto.chars().anyMatch(Character::isISOControl)) {
            error(campo, nombre + " tiene caracteres que no se pueden guardar.");
            return null;
        }
        return texto;
    }

    private @Nullable LocalDate fecha(String texto, LocalDate hoy, WorkSchedule horario) {
        LocalDate dia;
        try {
            if (!FECHA.matcher(texto).matches()) {
                error("date", "La fecha no es válida: usa AAAA-MM-DD.");
                return null;
            }
            dia = LocalDate.parse(texto);
        } catch (DateTimeParseException e) {
            error("date", "La fecha no existe en el calendario.");
            return null;
        }
        if (dia.isBefore(hoy)) {
            error("date", "La fecha ya pasó.");
            return null;
        }
        if (dia.isAfter(hoy.plusDays(DIAS_ADELANTE))) {
            error("date", "Solo se planifica hasta " + DIAS_ADELANTE + " días por adelantado.");
            return null;
        }
        if (horario.dia(dia).isEmpty()) {
            error("date", "Ese día no es laborable en el horario del centro.");
            return null;
        }
        return dia;
    }

    private @Nullable Integer carga(String texto) {
        if (texto.isEmpty()) {
            error("cargoKg", "Indica el peso en kilos.");
            return null;
        }
        BigDecimal kilos = numero(texto);
        if (kilos == null || kilos.signum() <= 0 || kilos.stripTrailingZeros().scale() > 0) {
            error("cargoKg", "El peso debe ser un número entero de kilos mayor que cero.");
            return null;
        }
        if (kilos.compareTo(BigDecimal.valueOf(CARGA_MAXIMA_KG)) > 0) {
            error("cargoKg", "El peso no puede superar " + CARGA_MAXIMA_KG + " kg.");
            return null;
        }
        return kilos.intValueExact();
    }

    private static @Nullable BigDecimal numero(String texto) {
        if (texto.length() > LARGO_DE_NUMERO) {
            return null;
        }
        try {
            return new BigDecimal(texto);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Sin franja vale el horario laboral del día (G-WPT-061). */
    private void franja(String desde, String hasta, WorkSchedule horario) {
        WorkSchedule.Day laboral = fecha == null ? null : horario.dia(fecha).orElse(null);
        if (desde.isEmpty() && hasta.isEmpty()) {
            if (laboral != null) {
                inicio = enQuito(laboral.start());
                fin = enQuito(laboral.end());
            }
            return;
        }
        LocalTime entrada = hora("windowStart", desde);
        LocalTime salida = hora("windowEnd", hasta);
        if (entrada == null || salida == null) {
            return;
        }
        if (!salida.isAfter(entrada)) {
            error("windowEnd", "La franja debe terminar después de empezar.");
            return;
        }
        if (laboral == null) {
            return;
        }
        String horas = " (de " + laboral.start() + " a " + laboral.end() + ").";
        if (entrada.isBefore(laboral.start())) {
            error("windowStart", "La franja empieza antes del horario laboral" + horas);
        }
        if (salida.isAfter(laboral.end())) {
            error("windowEnd", "La franja termina después del horario laboral" + horas);
        }
        inicio = enQuito(entrada);
        fin = enQuito(salida);
    }

    private @Nullable LocalTime hora(String campo, String texto) {
        if (texto.isEmpty()) {
            error(campo, "Indica las dos horas de la franja, o ninguna.");
            return null;
        }
        if (!HORA.matcher(texto).matches()) {
            error(campo, "La hora no es válida: usa HH:mm.");
            return null;
        }
        return LocalTime.parse(texto);
    }

    private OffsetDateTime enQuito(LocalTime hora) {
        return Objects.requireNonNull(fecha)
                .atTime(hora)
                .atZone(DeliveryWindowTemplate.ZONA)
                .toOffsetDateTime();
    }

    private void punto(String lat, String lon) {
        Double latitud =
                grados("lat", lat, CoordenadasEcuador::latitudValida, "La latitud", "-5.02 a 1.46");
        Double longitud =
                grados(
                        "lon",
                        lon,
                        CoordenadasEcuador::longitudValida,
                        "La longitud",
                        "-81.1 a -75.18");
        if (latitud != null && longitud != null && direccion != null) {
            ubicacion = punto(latitud, longitud, direccion);
        }
    }

    private @Nullable Double grados(
            String campo, String texto, DoublePredicate enEcuador, String nombre, String rango) {
        if (texto.isEmpty()) {
            error(campo, "Indica la latitud y la longitud juntas.");
            return null;
        }
        BigDecimal valor = numero(texto);
        if (valor == null) {
            error(campo, nombre + " debe ser un número con punto decimal.");
            return null;
        }
        double grados = valor.doubleValue();
        if (!enEcuador.test(grados)) {
            error(campo, nombre + " está fuera de Ecuador (de " + rango + ").");
            return null;
        }
        return grados;
    }
}
