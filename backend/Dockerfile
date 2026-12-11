FROM eclipse-temurin:25-jdk-alpine@sha256:22edbb1021420ae6e248519d1af07577742314d67d4c60fcbb2e285b7e47fa78 AS construcao
WORKDIR /app
COPY .mvn ./.mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src ./src
RUN ./mvnw -B -q package -DskipTests && mv target/backend-*.jar /app/backend.jar

FROM eclipse-temurin:25-jre-alpine@sha256:69c2a26e9894016e274c880fa542956d005b3755f84db765145185e87405bd89
WORKDIR /app
# Correções de segurança do sistema que a imagem oficial ainda não trouxe.
RUN apk upgrade --no-cache
RUN adduser -S -D -H -u 10001 app
COPY --from=construcao /app/backend.jar ./
USER 10001
ENV JAVA_TOOL_OPTIONS="-XX:MaxRAMPercentage=70"
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=120s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health/liveness >/dev/null || exit 1
# Aceita os comandos de terminal: docker compose run --rm backend criar-clube --time=...
ENTRYPOINT ["java", "-jar", "backend.jar"]
