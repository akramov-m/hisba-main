FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Dependencies first for better layer caching.
COPY pom.xml ./
RUN mvn -B -q dependency:go-offline

COPY src ./src
RUN mvn -B -q package -DskipTests && cp target/*.jar app.jar

FROM eclipse-temurin:21-jre AS runtime
WORKDIR /app
RUN useradd --create-home --uid 1001 app
COPY --from=build --chown=app:app /app/app.jar ./app.jar
USER app
EXPOSE 8080
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-jar", "app.jar"]
