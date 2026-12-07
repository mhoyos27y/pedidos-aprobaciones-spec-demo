# Imagen del servicio (Principio IV): multi-stage, imagen base mínima, usuario no root y HEALTHCHECK.

# --- Etapa 1: compilación con el JDK 25 ---
FROM eclipse-temurin:25-jdk-alpine AS build
WORKDIR /workspace
COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle gradle
RUN ./gradlew --version --no-daemon --console=plain
COPY api api
COPY config config
COPY src src
RUN ./gradlew bootJar --no-daemon --console=plain

# --- Etapa 2: ejecución con el JRE 25 ---
FROM eclipse-temurin:25-jre-alpine
RUN addgroup -S app && adduser -S -G app app
WORKDIR /app
COPY --from=build --chown=app:app /workspace/build/libs/app.jar app.jar
USER app
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=3s --start-period=60s --retries=5 \
  CMD wget -qO- http://localhost:8080/actuator/health/readiness | grep -q '"UP"' || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
