# syntax=docker/dockerfile:1
# Backend de Atlas Waypoint (API WebFlux en :8080). Contexto: la raiz de este repo.
FROM docker.io/library/eclipse-temurin:21-jdk AS build
WORKDIR /src
# Primero el wrapper y el pom: la capa de dependencias solo se rehace si cambian.
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw -B -ntp dependency:go-offline
COPY src src
# Los tests y los gates de calidad corren en CI; la imagen solo empaqueta.
RUN ./mvnw -B -ntp package -DskipTests -Dspotless.check.skip=true -Djacoco.skip=true -Dsin-calidad-estricta \
    && cp target/*.jar /app.jar

FROM docker.io/library/eclipse-temurin:21-jre
RUN groupadd --system --gid 10001 app && useradd --system --uid 10001 --gid app --no-create-home app
WORKDIR /app
COPY --from=build /app.jar app.jar
USER app
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=60s --retries=5 \
  CMD curl -fsS http://localhost:8080/actuator/health || exit 1
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
