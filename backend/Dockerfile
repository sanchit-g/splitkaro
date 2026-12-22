# The Maven version matches .mvn/wrapper, so the jar is built the same way here and on a laptop.
FROM maven:3.9.16-eclipse-temurin-21 AS build
WORKDIR /src

# Dependencies first, in a layer of their own: a code change then rebuilds without
# downloading them again.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

COPY src/main ./src/main
# Tests ran in `mvnw verify`; they need Docker themselves, so they cannot run in here.
RUN mvn -B -q package -Dmaven.test.skip=true && cp target/*.jar /app.jar

# Runs on the same image it was built with: one base to pull, cache and patch. The cost is
# size, and a JDK and Maven in the running container. For a leaner image, change this line
# to eclipse-temurin:21-jre; nothing below depends on the difference.
FROM maven:3.9.16-eclipse-temurin-21
RUN useradd --system --uid 10001 --no-create-home app
WORKDIR /app
COPY --from=build /app.jar app.jar
USER app

ENV SPRING_PROFILES_ACTIVE=prod
EXPOSE 8080
HEALTHCHECK --interval=10s --timeout=3s --start-period=60s --retries=3 \
    CMD curl -fsS http://localhost:8080/actuator/health || exit 1

# The heap is sized from the container's memory limit, not the host's. The rest is for
# everything the JVM keeps outside the heap: classes, compiled code, thread stacks.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=60", "-XX:+ExitOnOutOfMemoryError", "-jar", "app.jar"]
