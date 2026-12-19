# syntax=docker/dockerfile:1

# Which service the image runs when no target is given: agent or lab.
ARG SERVICE=agent

FROM eclipse-temurin:17-jdk AS build
WORKDIR /src
COPY . .
RUN --mount=type=cache,target=/root/.m2 ./mvnw -B -ntp -DskipTests package
RUN java -Djarmode=tools -jar chaos-lab/target/chaos-lab.jar extract --destination /out/lab \
 && java -Djarmode=tools -jar agent-infrastructure/target/break-my-prod-agent.jar extract --destination /out/agent

FROM eclipse-temurin:17-jre AS runtime
RUN useradd --system --uid 10001 app
WORKDIR /app

FROM runtime AS lab
COPY --from=build /out/lab .
# Starts once during the build and saves the loaded classes, so every later start is faster.
RUN java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -jar chaos-lab.jar
USER app
ENV JAVA_TOOL_OPTIONS="-Xmx160m"
EXPOSE 8081
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-XX:+ExitOnOutOfMemoryError", "-jar", "chaos-lab.jar"]

FROM runtime AS agent
COPY --from=build /out/agent .
# The embedding model is not needed here, and leaving it out avoids a download during the build.
RUN SPRING_AI_MODEL_EMBEDDING=openai \
    java -XX:ArchiveClassesAtExit=app.jsa -Dspring.context.exit=onRefresh -jar break-my-prod-agent.jar \
 && mkdir /cache && chown app /cache
USER app
ENV JAVA_TOOL_OPTIONS="-Xmx768m" EMBEDDING_CACHE=/cache
VOLUME /cache
EXPOSE 8080
ENTRYPOINT ["java", "-XX:SharedArchiveFile=app.jsa", "-XX:+ExitOnOutOfMemoryError", "-jar", "break-my-prod-agent.jar"]

FROM ${SERVICE}
