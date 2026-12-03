# syntax=docker/dockerfile:1

# --- Build stage: compile and package the Spring Boot jar (JDK 21) ---
FROM maven:3.10.0-eclipse-temurin-27 AS build
WORKDIR /build

# Prime the dependency cache from the POMs before copying sources, so edits to code don't re-download.
COPY pom.xml ./
COPY domain/pom.xml domain/
COPY application/pom.xml application/
COPY adapters-in-rest/pom.xml adapters-in-rest/
COPY adapters-in-messaging/pom.xml adapters-in-messaging/
COPY adapters-out-persistence/pom.xml adapters-out-persistence/
COPY adapters-out-messaging/pom.xml adapters-out-messaging/
COPY adapters-out-payment/pom.xml adapters-out-payment/
COPY bootstrap/pom.xml bootstrap/
COPY architecture-tests/pom.xml architecture-tests/
RUN mvn -B -q -ntp dependency:go-offline -DexcludeArtifactIds=domain,application || true

COPY . .
RUN mvn -B -q -ntp -DskipTests clean package

# --- Runtime stage: slim JRE, non-root ---
FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl \
    && rm -rf /var/lib/apt/lists/* \
    && groupadd --system app && useradd --system --gid app app
COPY --from=build /build/bootstrap/target/order-service.jar app.jar
HEALTHCHECK --interval=15s --timeout=5s --start-period=40s --retries=10 \
    CMD curl -fsS http://localhost:8080/actuator/health/liveness || exit 1
USER app
EXPOSE 8080
ENV JAVA_OPTS=""
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
