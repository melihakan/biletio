FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml pom.xml
COPY biletio-observability biletio-observability
COPY api-gateway/pom.xml api-gateway/pom.xml
COPY identity-service/pom.xml identity-service/pom.xml
COPY event-service/pom.xml event-service/pom.xml
COPY ticket-service/pom.xml ticket-service/pom.xml
COPY payment-service/pom.xml payment-service/pom.xml
COPY ticket-mail-function ticket-mail-function
RUN mvn -B -pl ticket-mail-function -am -DskipTests package

FROM public.ecr.aws/lambda/java:21
COPY --from=build /workspace/ticket-mail-function/target/lambda/lib/ ${LAMBDA_TASK_ROOT}/lib/
COPY --from=build /workspace/ticket-mail-function/target/classes/ ${LAMBDA_TASK_ROOT}/
CMD ["com.melih.biletio.mail.TicketMailHandler::handleRequest"]
