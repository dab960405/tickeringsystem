FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/ticketing-api-*.jar /app/ticketing-api.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/ticketing-api.jar"]
