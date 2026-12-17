# syntax=docker/dockerfile:1

# =============================================================================
# BodegaTech — API Spring Boot
#
# Multi-stage: la imagen final no lleva JDK ni Gradle, solo el JRE de Alpine.
# El perfil (staging/prod) no se hornea: entra por SPRING_PROFILES_ACTIVE.
#
#   docker build --build-arg APP_VERSION=v1.2.3 -t bodegatech-backend .
# =============================================================================

# --- Build -------------------------------------------------------------------
FROM eclipse-temurin:25-jdk-jammy AS build
WORKDIR /workspace

# El contexto se limita con .dockerignore: solo entran wrapper, build scripts y src.
COPY gradlew settings.gradle build.gradle ./
COPY gradle ./gradle
COPY src ./src

# El cache mount acelera reconstrucciones sin dejar la caché de Gradle en la imagen.
# bootJar no ejecuta tests: la suite corre en CI con Testcontainers.
ARG APP_VERSION=0.0.0-SNAPSHOT
ENV APP_VERSION=$APP_VERSION
RUN --mount=type=cache,target=/root/.gradle \
    chmod +x gradlew && \
    ./gradlew --no-daemon bootJar && \
    find build/libs -maxdepth 1 -name '*.jar' ! -name '*-plain.jar' \
        -exec cp {} /workspace/app.jar \;

# --- Runtime -----------------------------------------------------------------
FROM eclipse-temurin:25-jre-alpine AS runtime

# Usuario de sistema sin home interactivo ni shell de login.
RUN addgroup -S -g 10001 bodegatech && \
    adduser -S -u 10001 -G bodegatech -h /app -s /sbin/nologin bodegatech

WORKDIR /app
COPY --from=build --chown=10001:10001 /workspace/app.jar /app/app.jar

ARG APP_VERSION=0.0.0-SNAPSHOT
LABEL org.opencontainers.image.title="BodegaTech API" \
      org.opencontainers.image.description="Backend Spring Boot de BodegaTech" \
      org.opencontainers.image.version="${APP_VERSION}" \
      org.opencontainers.image.licenses="PolyForm-Noncommercial-1.0.0"

# MaxRAMPercentage deja margen para metaspace y stacks dentro del límite del
# contenedor; ExitOnOutOfMemoryError evita un proceso zombi respondiendo 200.
ENV TZ=UTC \
    MANAGEMENT_ADDRESS=0.0.0.0 \
    JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+ExitOnOutOfMemoryError -Djava.security.egd=file:/dev/urandom"

USER 10001
# 8081 es el puerto de management (Actuator). Es interno: no debe publicarse con -p.
EXPOSE 8080 8081

# Liveness, no readiness: un fallo temporal de PostgreSQL no debe reiniciar el
# contenedor. La readiness queda para Kubernetes y el balanceador.
HEALTHCHECK --interval=30s --timeout=5s --start-period=60s --retries=3 \
    CMD wget -qO- http://127.0.0.1:8081/actuator/health/liveness >/dev/null || exit 1

# `exec` convierte a la JVM en PID 1: SIGTERM llega directo y el apagado
# ordenado de Spring Boot (readiness REFUSING_TRAFFIC + 30 s) funciona.
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
