FROM eclipse-temurin:21-jre@sha256:d77e090ae1f6970c047b443c6f0a6c1358b0426d44432bb5a7753408cd43de0d
WORKDIR /app
COPY target/notification-service-*.jar /app/notification-service.jar
USER 10001:10001
ENTRYPOINT ["java", "-jar", "/app/notification-service.jar"]
