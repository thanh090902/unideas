# Multi-stage build: bien Maven build thanh 1 stage rieng, image chay that su chi con JRE + jar,
# khong mang theo Maven/JDK day (giam kich thuoc image, giam thoi gian pull tren Render free tier).
FROM eclipse-temurin:21-jdk AS build
WORKDIR /build

# Copy pom.xml truoc, tai dependency truoc khi copy source - Docker cache layer nay lai khi chi
# sua code (khong sua pom.xml), tranh tai lai toan bo dependency moi lan build.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN chmod +x mvnw && ./mvnw dependency:go-offline -B

COPY src/ src/
RUN ./mvnw package -DskipTests -B

FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar

# Render/Railway quy uoc dung bien PORT - uu tien PORT neu co, mac dinh 8080 khop voi
# server.port trong application.properties khi chay local (khong qua Docker).
ENTRYPOINT ["sh", "-c", "java -Dserver.port=${PORT:-8080} -jar app.jar"]
