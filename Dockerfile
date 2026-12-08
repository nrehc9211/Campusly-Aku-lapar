# Campusly for Railway (or any Docker host). Railway finds this file and builds it automatically.
# Settings come from Railway "Variables" (API_KEY, ADMIN_PASSWORD, ...), never from a file in GitHub.

# 1) Compile the Java code (same command as run.sh)
FROM eclipse-temurin:17-jdk AS build
WORKDIR /app
COPY src src
RUN mkdir out && javac -encoding UTF-8 --release 17 -d out -sourcepath src src/app/Main.java

# 2) Run it with a small Java runtime
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /app/out out
COPY web web
# First-run data: copied into the volume once by docker-entrypoint.sh
COPY data seed/data
COPY uploads seed/uploads
COPY docker-entrypoint.sh docker-entrypoint.sh
RUN sed -i 's/\r$//' docker-entrypoint.sh && chmod +x docker-entrypoint.sh

# Listen on every address (Railway's router must reach it); hide the demo Admin button online
ENV HOST=0.0.0.0 \
    DEMO_ADMIN=0 \
    STORAGE_DIR=/app/storage \
    JAVA_TOOL_OPTIONS="-Djava.awt.headless=true"
EXPOSE 8080
CMD ["./docker-entrypoint.sh"]
