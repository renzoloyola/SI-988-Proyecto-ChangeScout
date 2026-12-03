FROM eclipse-temurin:21-jdk-jammy AS build
WORKDIR /source
COPY gradle/ gradle/
COPY gradlew settings.gradle.kts build.gradle.kts gradle.properties ./
COPY backend/ backend/
RUN chmod +x gradlew && ./gradlew -PbackendOnly=true :backend:test :backend:installDist --no-daemon

FROM eclipse-temurin:21-jre-jammy
RUN groupadd --gid 10001 changescout && useradd --uid 10001 --gid changescout --no-create-home changescout
WORKDIR /opt/changescout
COPY --from=build --chown=10001:10001 /source/backend/build/install/backend/ ./
USER 10001:10001
ENV PORT=8080 JAVA_OPTS="-XX:MaxRAMPercentage=70.0 -XX:+ExitOnOutOfMemoryError"
EXPOSE 8080
ENTRYPOINT ["/opt/changescout/bin/backend"]
