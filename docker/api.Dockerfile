# Builds the API from its own unmodified repository, checked out in the api folder.
FROM maven:3.9.16-eclipse-temurin-21-noble AS build
WORKDIR /api
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp package -DskipTests

FROM eclipse-temurin:21-jre-noble
RUN useradd --system api
USER api
WORKDIR /app
COPY --from=build /api/target/events-api-*.jar api.jar
CMD ["java", "-jar", "api.jar"]
