# Builds one backend service: docker build --build-arg SERVICE=auth-service .
# web-bff has its own Dockerfile because it also builds the web app.
FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /workspace
COPY pom.xml .
COPY auth-service/pom.xml auth-service/
COPY risk-service/pom.xml risk-service/
COPY api-gateway/pom.xml api-gateway/
COPY web-bff/pom.xml web-bff/
COPY device-service/pom.xml device-service/
COPY notification-service/pom.xml notification-service/
RUN mvn -B -q dependency:go-offline
COPY auth-service/src auth-service/src
COPY risk-service/src risk-service/src
COPY api-gateway/src api-gateway/src
COPY device-service/src device-service/src
COPY notification-service/src notification-service/src
ARG SERVICE
RUN mvn -B -q -pl ${SERVICE} package -DskipTests

FROM eclipse-temurin:21-jre-alpine
ARG SERVICE
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/${SERVICE}/target/${SERVICE}-*.jar app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
