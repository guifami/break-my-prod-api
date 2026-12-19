# syntax=docker/dockerfile:1
FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -DskipTests package

FROM eclipse-temurin:17-jre AS runtime
RUN useradd --system --uid 10001 app
WORKDIR /app

FROM runtime AS lab
COPY --from=build /src/chaos-lab/target/chaos-lab.jar app.jar
USER app
EXPOSE 8081
ENTRYPOINT ["java", "-Xmx160m", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]

FROM runtime AS agent
RUN mkdir /cache && chown app /cache
COPY --from=build /src/agent-infrastructure/target/break-my-prod-agent.jar app.jar
USER app
ENV EMBEDDING_CACHE=/cache
VOLUME /cache
EXPOSE 8080
ENTRYPOINT ["java", "-Xmx768m", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
