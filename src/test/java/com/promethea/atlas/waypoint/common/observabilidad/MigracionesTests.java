package com.promethea.atlas.waypoint.common.observabilidad;

import org.junit.jupiter.api.Test;

/*
ESQUELETO · MigracionesTests
Qué es     Prueba de integración de Liquibase contra Postgres real (etapas 1 y 2 de P17, criterio 2).
Corre con  `./mvnw verify`, con Podman encendido.
Terminaste Las dos pruebas pasan. Al terminar, borra este comentario.
Concepto   Checksum. Liquibase guarda en databasechangelog una huella de cada changeSet aplicado.
           Si alguien edita el archivo, la huella no coincide y el arranque falla: es lo que impide
           editar un changeSet ya aplicado (ADR 0002).
*/
class MigracionesTests {

    /*
    0 · Preparación común
    Anota     @Import(TestcontainersConfiguration.class) y @SpringBootTest.
    Campos    @Autowired DatabaseClient db y @Autowired DataSourceProperties o, más simple, el
              contenedor: @Autowired PostgreSQLContainer postgres, que es un bean de
              TestcontainersConfiguration.
    */

    /*
    1 · seAplicanTodosLosChangeSets   (criterio 2, etapa 1)
    Prepara   int esperados: cuántas veces aparece "- changeSet:" en los archivos de
              src/main/resources/db/changelog/changes/. Pista: PathMatchingResourcePatternResolver
              con "classpath:db/changelog/changes/*.yaml" y el texto de cada uno.
    Comprueba SELECT count(*) FROM databasechangelog da esperados.
    */
    @Test
    void seAplicanTodosLosChangeSets() {}

    /*
    2 · unChangeSetEditadoNoPasaLaValidacion   (criterio 2, camino de error 2)
    Prepara   Un ResourceAccessor que entrega los mismos archivos salvo 001-esquema-inicial.yaml,
              al que le cambia un comentario de columna (remarks).
    Ejecuta   Con una conexión JDBC al contenedor: new Liquibase(el changelog maestro, ese accesor,
              la base) y liquibase.validate().
    Comprueba assertThatThrownBy(...).isInstanceOf(ValidationFailedException.class).
    Pista     DatabaseFactory.getInstance().findCorrectDatabaseImplementation(new
              JdbcConnection(DriverManager.getConnection(postgres.getJdbcUrl(),
              postgres.getUsername(), postgres.getPassword()))). Para el accesor, extiende
              ClassLoaderResourceAccessor y sobrescribe getAll para devolver un
              StringResource con el texto editado cuando la ruta termina en 001-esquema-inicial.yaml.
    Ojo       No edites el archivo real: la prueba arma la copia en memoria.
    */
    @Test
    void unChangeSetEditadoNoPasaLaValidacion() {}
}
