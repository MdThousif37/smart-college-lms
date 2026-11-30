FROM maven:3.9-eclipse-temurin-17 AS build

WORKDIR /workspace
COPY pom.xml .
COPY src ./src
RUN mvn -B -ntp clean package

FROM eclipse-temurin:17-jre

WORKDIR /app
COPY --from=build /workspace/target/smart-college-lms-1.0.0.jar /app/app.jar
RUN useradd --system --uid 10001 --create-home appuser \
    && mkdir -p /app/library-uploads \
    && chown -R appuser:appuser /app
USER appuser

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
