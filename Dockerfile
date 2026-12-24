FROM maven:3.9.16-eclipse-temurin-21-noble
WORKDIR /suite

# Downloads libraries and the Allure tool in their own layer, so a test change does not repeat it.
COPY pom.xml .
RUN mvn -B -ntp verify -DskipITs

COPY src ./src
CMD ["mvn", "-B", "-ntp", "verify"]
