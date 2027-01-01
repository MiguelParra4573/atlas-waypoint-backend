package com.promethea.atlas.waypoint.place.application;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.jspecify.annotations.Nullable;

/**
 * Las partes de una dirección escrita. No normaliza las palabras (de eso se encarga el catálogo):
 * solo separa la calle, el número de casa, la calle que cruza y lo que va aparte entre comas.
 *
 * @param calle lo que va antes del número; todo el primer tramo si no hay número
 * @param numero el número de casa en una sola forma ("n34-120" es igual que "N34 120")
 * @param puerta los dígitos finales del número, para buscar en el catálogo
 * @param cruce la calle que va después de "y", "entre" o "esquina"
 * @param aparte los demás tramos: parroquia o referencias
 * @param conTipoDeVia empieza por "avenida", "calle" o su abreviatura
 */
record DireccionEscrita(
        String calle,
        @Nullable String numero,
        String puerta,
        String cruce,
        List<String> aparte,
        boolean conTipoDeVia) {

    /** "N34-120", "n34 120", "Oe5-23", "OE-420": cuadrante, manzana y casa. */
    private static final Pattern DE_CUADRANTE =
            Pattern.compile(
                    "(?<![\\p{L}\\p{N}])(oe|[nseo])(?:\\s*-\\s*|\\s*(\\d{1,3}[a-z]?)(?:\\s*-\\s*|\\s+))"
                        + "(\\d{1,4}[a-z]?)(?![\\p{L}\\p{N}])");

    /** "Cuenca 477": solo al final, para no tomar el 10 de "10 de Agosto". */
    private static final Pattern SUELTO =
            Pattern.compile("(?<=\\s)(?:#\\s*)?(\\d{2,5}[a-z]?)(?=\\s*$|\\s+(?:y|e|entre|esq)\\s)");

    private static final Pattern CONECTOR =
            Pattern.compile("^[\\s.\\-]*(?:y|e|&|entre|esq\\.?|esquina)(?![\\p{L}\\p{N}])");

    /** "C." y "Cll." son "calle"; "calle C" se queda como está. */
    private static final Pattern CALLE_ABREVIADA = Pattern.compile("^(?:c\\.|cll\\.?|cl\\.)\\s*");

    private static final Pattern TIPO_DE_VIA =
            Pattern.compile("^(?:av\\.|(?:av|avda|ave|avenida|calle)(?![\\p{L}\\p{N}])).*");

    private static final Pattern CIUDAD =
            Pattern.compile("(?:[\\s\\-]+(?:d\\.?m\\.? )?(?:quito|ecuador|pichincha))+\\.?$");

    private static final Pattern SOLO_CIUDAD = Pattern.compile("quito|ecuador|pichincha|dmq");

    private static final Pattern SEPARADOR = Pattern.compile("[,;\\n]");

    static DireccionEscrita de(String texto) {
        List<String> tramos = new ArrayList<>();
        for (String tramo : SEPARADOR.splitAsStream(texto.toLowerCase(Locale.ROOT)).toList()) {
            String limpio = tramo.strip().replaceAll("\\s+", " ");
            if (!limpio.isEmpty() && !SOLO_CIUDAD.matcher(limpio).matches()) {
                tramos.add(limpio);
            }
        }
        if (tramos.isEmpty()) {
            return new DireccionEscrita("", null, "", "", List.of(), false);
        }
        int conNumero = 0;
        @Nullable Matcher hallado = null;
        for (int i = 0; i < tramos.size() && hallado == null; i++) {
            hallado = numeroEn(tramos.get(i));
            conNumero = hallado == null ? 0 : i;
        }
        String principal = tramos.remove(conNumero);
        String calle = principal;
        String resto = "";
        String numero = null;
        String puerta = "";
        if (hallado != null) {
            calle = principal.substring(0, hallado.start()).strip();
            resto = principal.substring(hallado.end()).strip();
            if (hallado.pattern() == DE_CUADRANTE) {
                String cuadrante = hallado.group(1).equals("o") ? "oe" : hallado.group(1);
                String manzana = hallado.group(2) == null ? "" : hallado.group(2);
                puerta = hallado.group(3);
                numero = cuadrante + manzana + "-" + puerta;
            } else {
                puerta = hallado.group(1);
                numero = puerta;
            }
            // "Av. Amazonas, N34-120": la calle quedó en el tramo anterior.
            if (calle.isEmpty() && conNumero > 0) {
                calle = tramos.remove(conNumero - 1);
            }
        }
        String cruce = "";
        Matcher conector = CONECTOR.matcher(resto);
        if (conector.find()) {
            cruce = resto.substring(conector.end()).strip();
        } else if (!resto.isEmpty()) {
            String aparte = CIUDAD.matcher(" " + resto).replaceAll("").strip();
            if (!aparte.isEmpty()) {
                tramos.add(0, aparte);
            }
        }
        calle = CIUDAD.matcher(calle).replaceAll("");
        cruce = CIUDAD.matcher(cruce).replaceAll("");
        String sinAbreviatura = CALLE_ABREVIADA.matcher(calle).replaceFirst("");
        boolean conTipoDeVia =
                !sinAbreviatura.equals(calle) || TIPO_DE_VIA.matcher(sinAbreviatura).matches();
        return new DireccionEscrita(
                sinAbreviatura, numero, puerta, cruce, List.copyOf(tramos), conTipoDeVia);
    }

    private static @Nullable Matcher numeroEn(String tramo) {
        Matcher cuadrante = DE_CUADRANTE.matcher(tramo);
        if (cuadrante.find()) {
            return cuadrante;
        }
        Matcher suelto = SUELTO.matcher(tramo);
        return suelto.find() ? suelto : null;
    }
}
