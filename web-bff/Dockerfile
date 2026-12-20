# Builds the web app and the BFF that serves it: docker build -f web-bff/Dockerfile .
FROM node:22-alpine AS frontend
WORKDIR /frontend
COPY frontend/package.json frontend/package-lock.json ./
RUN npm ci --no-audit --no-fund
COPY frontend/ ./
RUN npm run build

FROM maven:3.10.2-eclipse-temurin-27 AS build
WORKDIR /workspace
COPY pom.xml .
COPY auth-service/pom.xml auth-service/
COPY risk-service/pom.xml risk-service/
COPY api-gateway/pom.xml api-gateway/
COPY web-bff/pom.xml web-bff/
COPY device-service/pom.xml device-service/
COPY notification-service/pom.xml notification-service/
RUN mvn -B -q -pl web-bff -am dependency:go-offline
COPY web-bff/src web-bff/src
COPY --from=frontend /frontend/dist web-bff/src/main/resources/static
RUN mvn -B -q -pl web-bff package -DskipTests

FROM eclipse-temurin:21-jre-alpine
RUN addgroup -S app && adduser -S app -G app
USER app
WORKDIR /app
COPY --from=build /workspace/web-bff/target/web-bff-*.jar app.jar
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
