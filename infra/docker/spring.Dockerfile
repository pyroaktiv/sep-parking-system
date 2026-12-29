# Zajednički Dockerfile za sve Spring Boot servise. Kontekst je koren repozitorijuma.
#   docker build -f infra/docker/spring.Dockerfile --build-arg MODULE=parking/backend .
FROM maven:3.9-eclipse-temurin-21 AS build
ARG MODULE
WORKDIR /src
COPY pom.xml .
COPY shared shared
COPY parking/backend/pom.xml parking/backend/pom.xml
COPY psp/core/pom.xml psp/core/pom.xml
COPY psp/plugins/bank-plugin/pom.xml psp/plugins/bank-plugin/pom.xml
COPY psp/plugins/crypto-plugin/pom.xml psp/plugins/crypto-plugin/pom.xml
COPY psp/plugins/paypal-plugin/pom.xml psp/plugins/paypal-plugin/pom.xml
COPY bank/backend/pom.xml bank/backend/pom.xml
COPY ${MODULE}/src ${MODULE}/src
RUN --mount=type=cache,target=/root/.m2 mvn -q -B -pl ${MODULE} -am package -DskipTests \
    && cp ${MODULE}/target/*-SNAPSHOT.jar /app.jar

FROM eclipse-temurin:21-jre-alpine
# Servis ne radi kao root.
RUN addgroup -S app && adduser -S -G app app
USER app
COPY --from=build /app.jar /app/app.jar
ENV TZ=UTC
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "/app/app.jar"]
