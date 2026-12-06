FROM maven:3.9-eclipse-temurin-25 AS build
WORKDIR /workspace
COPY pom.xml pom.xml
COPY biletio-observability biletio-observability
COPY api-gateway api-gateway
COPY identity-service identity-service
COPY event-service event-service
COPY ticket-service ticket-service
COPY payment-service payment-service
COPY ticket-mail-function/pom.xml ticket-mail-function/pom.xml
COPY docs/openapi docs/openapi
COPY infrastructure/docker infrastructure/docker
RUN --mount=type=cache,target=/root/.m2 mvn -B -ntp -DskipTests -pl api-gateway,identity-service,event-service,ticket-service,payment-service -am package
RUN javac -d /healthcheck infrastructure/docker/Healthcheck.java infrastructure/docker/JwtKeys.java

FROM eclipse-temurin:25-jre AS runtime
WORKDIR /app
ENV SERVER_ADDRESS=0.0.0.0
ENV SPRING_CONFIG_ADDITIONAL_LOCATION=file:/config/application.yaml
ENV LOKI_URL=http://loki:3100/loki/api/v1/push
COPY --from=build /healthcheck /healthcheck
HEALTHCHECK --interval=10s --timeout=5s --start-period=90s --retries=12 CMD ["java", "-cp", "/healthcheck", "Healthcheck"]
ENTRYPOINT ["java", "-jar", "/app/application.jar"]

FROM runtime AS jwt-init
ENTRYPOINT ["java", "-cp", "/healthcheck", "JwtKeys"]

FROM runtime AS identity-service
COPY --from=build /workspace/identity-service/target/identity-service-0.0.1-SNAPSHOT.jar /app/application.jar

FROM runtime AS event-service
COPY --from=build /workspace/event-service/target/event-service-0.0.1-SNAPSHOT.jar /app/application.jar

FROM runtime AS ticket-service
COPY --from=build /workspace/ticket-service/target/ticket-service-0.0.1-SNAPSHOT.jar /app/application.jar

FROM runtime AS payment-service
COPY --from=build /workspace/payment-service/target/payment-service-0.0.1-SNAPSHOT.jar /app/application.jar

FROM runtime AS api-gateway
COPY --from=build /workspace/api-gateway/target/api-gateway-0.0.1-SNAPSHOT.jar /app/application.jar
