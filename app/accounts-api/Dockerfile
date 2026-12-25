FROM maven:3-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q package -DskipTests

FROM quay.io/wildfly/wildfly:latest-jdk21
COPY --from=build /src/target/accounts-api.war /opt/jboss/wildfly/standalone/deployments/
