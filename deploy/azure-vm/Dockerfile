FROM eclipse-temurin:21-jre-jammy
WORKDIR /opt/changescout
COPY --chown=10001:10001 backend/ ./
RUN chmod +x bin/backend
USER 10001:10001
ENV PORT=8080
EXPOSE 8080
ENTRYPOINT ["/opt/changescout/bin/backend"]
