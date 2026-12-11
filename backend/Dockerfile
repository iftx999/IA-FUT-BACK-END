FROM eclipse-temurin:21-jdk-alpine@sha256:c07bb82e004a166b5d3d63b84ad70e2e822f228505e2e0c0b8dfdc2890d22f13 AS construcao
WORKDIR /app
COPY .mvn ./.mvn
COPY mvnw pom.xml ./
RUN ./mvnw -B -q dependency:go-offline
COPY src ./src
RUN ./mvnw -B -q package -DskipTests && mv target/backend-*.jar /app/backend.jar

FROM eclipse-temurin:21-jre-alpine@sha256:5d7689f47d670aca766b9503a70bccc2d73b4eb9221ae8f714ae958313c4ce70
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
