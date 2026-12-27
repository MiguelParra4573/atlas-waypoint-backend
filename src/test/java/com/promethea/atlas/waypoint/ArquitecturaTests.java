package com.promethea.atlas.waypoint;

import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.classes;
import static com.tngtech.archunit.lang.syntax.ArchRuleDefinition.noClasses;

import com.tngtech.archunit.base.DescribedPredicate;
import com.tngtech.archunit.core.domain.Dependency;
import com.tngtech.archunit.core.domain.JavaClass;
import com.tngtech.archunit.core.domain.JavaClasses;
import com.tngtech.archunit.core.importer.ClassFileImporter;
import com.tngtech.archunit.core.importer.ImportOption;
import com.tngtech.archunit.lang.ArchCondition;
import com.tngtech.archunit.lang.ConditionEvents;
import com.tngtech.archunit.lang.SimpleConditionEvent;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.Test;

/**
 * Las reglas de dependencia de {@code docs/arquitectura.md} (monolito modular con módulos
 * hexagonales), comprobadas en el build. Una regla que no falla el build es una sugerencia, no una
 * regla: si alguna de estas molesta, se discute el documento y se cambia acá, no se desactiva.
 *
 * <p>Se analiza solo {@code src/main}: los tests cruzan módulos a propósito para montar sus datos.
 */
class ArquitecturaTests {

    private static final String RAIZ = "com.promethea.atlas.waypoint";

    /** Los módulos de negocio del monolito. {@code common} no es uno: es soporte transversal. */
    private static final Set<String> MODULOS =
            Set.of("fleet", "delivery", "telemetry", "alert", "security", "kpi", "place");

    private static final JavaClasses CLASES =
            new ClassFileImporter()
                    .withImportOption(ImportOption.Predefined.DO_NOT_INCLUDE_TESTS)
                    .importPackages(RAIZ);

    // ---------- Reglas 1 a 3: las capas, dentro de cada módulo ----------

    /**
     * Regla 1. El dominio no sabe que existe un framework. Las anotaciones de mapeo de Spring Data
     * son la excepción deliberada: son la concesión documentada de "un solo modelo, anotado", que
     * evita el triple modelo de Clean. Todo lo demás de Spring, R2DBC y Kafka queda afuera.
     */
    @Test
    void el_dominio_no_depende_del_framework() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage(
                        "org.springframework.boot..",
                        "org.springframework.context..",
                        "org.springframework.data.r2dbc..",
                        "org.springframework.data.repository..",
                        "org.springframework.http..",
                        "org.springframework.stereotype..",
                        "org.springframework.web..",
                        "io.r2dbc..",
                        "org.apache.kafka..",
                        "org.springframework.kafka..",
                        "reactor.kafka..")
                .because(
                        "el dominio se prueba sin contenedores ni broker; solo se le permiten las"
                                + " anotaciones de mapeo de Spring Data (concesion documentada)")
                .check(CLASES);
    }

    /** Regla 1. El dominio es el centro: no mira hacia afuera, ni a los casos de uso. */
    @Test
    void el_dominio_no_depende_de_las_capas_de_afuera() {
        noClasses()
                .that()
                .resideInAPackage("..domain..")
                .should()
                .dependOnClassesThat()
                .resideInAnyPackage("..application..", "..infrastructure..")
                .because("las dependencias apuntan hacia adentro, nunca al reves")
                .check(CLASES);
    }

    /**
     * Regla 2. Los casos de uso declaran puertos; no conocen a quien los implementa. Es lo que
     * permite probarlos con dobles en vez de con Postgres y Kafka.
     *
     * <p>{@code allowEmptyShould}: todavía no hay casos de uso (llegan con los endpoints de la Fase
     * 1). Quitar esta línea en cuanto exista la primera clase en {@code ..application..}.
     */
    @Test
    void los_casos_de_uso_no_dependen_de_los_adaptadores() {
        noClasses()
                .that()
                .resideInAPackage("..application..")
                .should()
                .dependOnClassesThat()
                .resideInAPackage("..infrastructure..")
                .because("el caso de uso define el puerto; el adaptador lo implementa")
                .allowEmptyShould(true)
                .check(CLASES);
    }

    // ---------- Regla 4: la frontera entre módulos ----------

    /**
     * Regla 4. Un módulo entra a otro solo por su paquete {@code application}, nunca a su dominio
     * ni a sus adaptadores. Esta es la regla que distingue un monolito modular de un monolito con
     * carpetas, y la que mantiene viva la opción de extraer un módulo como servicio aparte.
     */
    @Test
    void entre_modulos_solo_se_entra_por_application() {
        classes()
                .should(soloEntrarAOtroModuloPorSuApplication())
                .because(
                        "la frontera entre modulos es la que permitiria extraer uno como servicio"
                                + " sin reescribir su dominio")
                .check(CLASES);
    }

    /** Regla 4. Sin ciclos entre módulos: un ciclo es una frontera que no existe. */
    @Test
    void no_hay_ciclos_entre_modulos() {
        com.tngtech.archunit.library.dependencies.SlicesRuleDefinition.slices()
                .matching(RAIZ + ".(*)..")
                .should()
                .beFreeOfCycles()
                .check(CLASES);
    }

    // ---------- Regla 5: common ----------

    /** Regla 5. {@code common} es soporte transversal: lo usan todos y no conoce a ninguno. */
    @Test
    void common_no_depende_de_ningun_modulo() {
        noClasses()
                .that()
                .resideInAPackage(RAIZ + ".common..")
                .should()
                .dependOnClassesThat(
                        DescribedPredicate.describe(
                                "son de un modulo de negocio",
                                clase -> moduloDe(clase).isPresent()))
                .because("si common conociera un modulo, dejaria de ser transversal")
                .check(CLASES);
    }

    // ---------- apoyo ----------

    /**
     * El módulo al que pertenece una clase: el primer segmento del paquete después de la raíz, si
     * es uno de los módulos de negocio. Vacío para {@code common}, para la clase de arranque y para
     * todo lo que no sea de este proyecto.
     */
    private static Optional<String> moduloDe(JavaClass clase) {
        String paquete = clase.getPackageName();
        if (!paquete.startsWith(RAIZ + ".")) {
            return Optional.empty();
        }
        String resto = paquete.substring(RAIZ.length() + 1);
        int punto = resto.indexOf('.');
        String primero = punto < 0 ? resto : resto.substring(0, punto);
        return MODULOS.contains(primero) ? Optional.of(primero) : Optional.empty();
    }

    private static boolean esApiDeModulo(JavaClass clase) {
        return clase.getPackageName().contains(".application");
    }

    private static ArchCondition<JavaClass> soloEntrarAOtroModuloPorSuApplication() {
        return new ArchCondition<>("entrar a otro modulo solo por su paquete application") {
            @Override
            public void check(JavaClass origen, ConditionEvents eventos) {
                Optional<String> moduloOrigen = moduloDe(origen);
                if (moduloOrigen.isEmpty()) {
                    return;
                }
                for (Dependency dependencia : origen.getDirectDependenciesFromSelf()) {
                    JavaClass destino = dependencia.getTargetClass();
                    Optional<String> moduloDestino = moduloDe(destino);
                    if (moduloDestino.isEmpty()
                            || moduloDestino.get().equals(moduloOrigen.get())
                            || esApiDeModulo(destino)) {
                        continue;
                    }
                    eventos.add(
                            SimpleConditionEvent.violated(
                                    origen,
                                    "el modulo "
                                            + moduloOrigen.get()
                                            + " entra a "
                                            + moduloDestino.get()
                                            + " por fuera de su paquete application: "
                                            + dependencia.getDescription()));
                }
            }
        };
    }
}
