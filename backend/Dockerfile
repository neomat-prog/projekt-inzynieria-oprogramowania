# Build: Maven + JDK 21, unit tests run during the build
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY pom.xml .
RUN mvn -B -q dependency:go-offline
COPY src ./src
RUN mvn -B package

# Runtime: JRE 21 only
FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 cinerent
WORKDIR /app
COPY --from=build /src/target/cinerent-backend.jar app.jar
USER cinerent
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
