FROM maven:3.9.15-eclipse-temurin-26 AS build

WORKDIR /workspace
COPY . .
RUN mvn -B -ntp -pl memory-server -am package -DskipTests

FROM eclipse-temurin:21-jre

WORKDIR /app
COPY --from=build /workspace/memory-server/target/memory-server-*.jar /app/java-agent-memory.jar

USER 10001:10001
EXPOSE 8080

ENTRYPOINT ["java", "-jar", "/app/java-agent-memory.jar"]
