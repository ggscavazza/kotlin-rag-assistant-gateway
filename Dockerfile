FROM eclipse-temurin:17-jdk-alpine AS build
WORKDIR /app

COPY gradlew settings.gradle.kts build.gradle.kts ./
COPY gradle ./gradle
RUN chmod +x gradlew && ./gradlew dependencies --no-daemon

COPY src ./src
RUN ./gradlew installDist --no-daemon

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S appgroup && adduser -S appuser -G appgroup

COPY --from=build /app/build/install/kotlin-rag-assistant-gateway /app
RUN chown -R appuser:appgroup /app

USER appuser
EXPOSE 8083
ENTRYPOINT ["/app/bin/kotlin-rag-assistant-gateway"]
