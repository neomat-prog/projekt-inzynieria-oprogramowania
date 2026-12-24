# One image per service, built from the module given in MODULE, e.g.
#   docker build -f services/Dockerfile --build-arg MODULE=services/rental-service .
# The build context is the repository root, because every service needs libs/common.
FROM maven:3.10.2-eclipse-temurin-27 AS build
ARG MODULE
WORKDIR /src
COPY pom.xml .
COPY libs libs
COPY gateway gateway
COPY services services
RUN --mount=type=cache,target=/root/.m2 mvn -B -q -pl ${MODULE} -am package -DskipTests \
 && cp ${MODULE}/target/*.jar /app.jar

FROM eclipse-temurin:21-jre
RUN useradd --system --uid 10001 cinerent
WORKDIR /app
COPY --from=build /app.jar app.jar
USER cinerent
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
