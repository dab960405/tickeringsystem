FROM eclipse-temurin:21-jre
WORKDIR /app
COPY target/notification-service-*.jar /app/notification-service.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/notification-service.jar"]
