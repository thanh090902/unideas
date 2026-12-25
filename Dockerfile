# Multi-stage build: Maven build runs in its own stage so the final runtime image only ships
# the JRE + jar, not the full Maven/JDK toolchain (smaller image, faster pulls on Render's free tier).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Copy pom.xml first and resolve dependencies before copying source - this keeps the Docker
# cache layer valid on code-only changes (no pom.xml edit), avoiding a full dependency
# re-download on every build.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src/ src/
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar

# Render/Railway inject the PORT env var by convention - prefer it when set, falling back to
# 8080 to match server.port in application.properties when running locally without Docker.
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-8080} -jar app.jar"]
