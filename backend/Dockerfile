FROM eclipse-temurin:21-jdk-alpine AS construcao
WORKDIR /app
COPY .mvn ./.mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src ./src
RUN ./mvnw -B -q package -DskipTests && mv target/backend-*.jar /app/backend.jar

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN adduser -S -D -H -u 10001 app
COPY --from=construcao /app/backend.jar ./
USER 10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=120s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/liveness >/dev/null || exit 1
# Aceita os comandos de terminal: docker compose run --rm backend criar-clube --time=...
ENTRYPOINT ["java", "-jar", "backend.jar"]
