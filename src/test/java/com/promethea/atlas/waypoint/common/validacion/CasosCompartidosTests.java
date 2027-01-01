package com.promethea.atlas.waypoint.common.validacion;

import static org.assertj.core.api.Assertions.assertThat;

import com.promethea.atlas.waypoint.security.domain.InvalidRoleDefinitionException;
import com.promethea.atlas.waypoint.security.domain.Permission;
import com.promethea.atlas.waypoint.security.domain.Role;
import com.promethea.atlas.waypoint.security.infrastructure.rest.RoleRequest;
import com.promethea.atlas.waypoint.security.infrastructure.rest.UserRequest;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import java.io.IOException;
import java.io.InputStream;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.function.Predicate;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import tools.jackson.core.type.TypeReference;
import tools.jackson.databind.json.JsonMapper;

/**
 * La misma tabla de casos que corre el frontend en {@code src/shared/validacion/casos.json}: el
 * archivo es idéntico en los dos repos. Un caso nuevo se agrega en los dos (ficha T02, criterio 7).
 */
class CasosCompartidosTests {

    record Casos(List<String> validos, List<String> invalidos) {}

    private static final Validator VALIDADOR =
            Validation.buildDefaultValidatorFactory().getValidator();

    private static final Map<String, Predicate<String>> REGLAS =
            Map.of(
                    "placa", Placas::esValida,
                    "cedula", Cedulas::esValida,
                    "imei", Imeis::esValido,
                    "latitud", v -> CoordenadasEcuador.latitudValida(Double.parseDouble(v)),
                    "longitud", v -> CoordenadasEcuador.longitudValida(Double.parseDouble(v)),
                    "correo", CasosCompartidosTests::correoValido,
                    "nombrePersona", NombresPersona::esValido,
                    "celular", Celulares::esValido,
                    "codigoRol", CasosCompartidosTests::codigoDeRolValido);

    private static boolean sinErrorEn(Object cuerpo, String campo) {
        return VALIDADOR.validate(cuerpo).stream()
                .noneMatch(v -> v.getPropertyPath().toString().equals(campo));
    }

    private static boolean correoValido(String correo) {
        return sinErrorEn(new UserRequest(correo, "Ana", "ADMIN", null, null, null), "email");
    }

    /** Lo miran la petición y el dominio: vale si lo aceptan los dos. */
    private static boolean codigoDeRolValido(String codigo) {
        if (!sinErrorEn(new RoleRequest(codigo, "Rol", "Rol", List.of("VER_OPERACION")), "code")) {
            return false;
        }
        try {
            return new Role(codigo, "Rol", "Rol", Set.of(Permission.VER_OPERACION))
                    .code()
                    .equals(codigo);
        } catch (InvalidRoleDefinitionException e) {
            return false;
        }
    }

    private static Map<String, Casos> tabla() {
        try (InputStream json =
                CasosCompartidosTests.class.getResourceAsStream("/validacion/casos.json")) {
            return JsonMapper.shared()
                    .readValue(Objects.requireNonNull(json), new TypeReference<>() {});
        } catch (IOException e) {
            throw new IllegalStateException(e);
        }
    }

    static Stream<Arguments> casos() {
        return tabla().entrySet().stream()
                .flatMap(
                        e ->
                                Stream.concat(
                                        e.getValue().validos().stream()
                                                .map(v -> Arguments.of(e.getKey(), v, true)),
                                        e.getValue().invalidos().stream()
                                                .map(v -> Arguments.of(e.getKey(), v, false))));
    }

    @Test
    void cadaReglaTieneCasos() {
        assertThat(tabla().keySet()).isEqualTo(REGLAS.keySet());
    }

    @ParameterizedTest(name = "{0}: «{1}» válido={2}")
    @MethodSource("casos")
    void elBackendJuzgaIgualQueElFrontend(String regla, String valor, boolean valido) {
        assertThat(Objects.requireNonNull(REGLAS.get(regla)).test(valor)).isEqualTo(valido);
    }
}
