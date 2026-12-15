# Build context is the repo ROOT (see docker-compose.yml).
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /workspace

COPY pom.xml .
COPY common/pom.xml common/pom.xml
COPY auth-service/pom.xml auth-service/pom.xml
COPY workflow-service/pom.xml workflow-service/pom.xml
COPY task-execution-service/pom.xml task-execution-service/pom.xml
COPY notification-service/pom.xml notification-service/pom.xml

COPY common common
COPY workflow-service workflow-service

RUN mvn -q -B -pl workflow-service -am package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /workspace/workflow-service/target/workflow-service-*.jar app.jar
EXPOSE 8082
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
