FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY pom.xml .
COPY engine ./engine
COPY backend ./backend
COPY cli/pom.xml ./cli/pom.xml
RUN mvn -B -pl backend -am -DskipTests package

FROM eclipse-temurin:21-jre-alpine
WORKDIR /app
RUN addgroup -S dbbridge && adduser -S dbbridge -G dbbridge
COPY --from=build /workspace/backend/target/dbbridge-api-0.0.1-SNAPSHOT.jar app.jar
RUN chown dbbridge:dbbridge /app/app.jar
USER dbbridge
EXPOSE 8080
HEALTHCHECK --interval=15s --timeout=5s --start-period=30s --retries=5 \
  CMD wget -qO- http://127.0.0.1:8080/actuator/health >/dev/null || wget --no-check-certificate -qO- https://127.0.0.1:8080/actuator/health >/dev/null || exit 1
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-XX:+ExitOnOutOfMemoryError", "-jar", "/app/app.jar"]
