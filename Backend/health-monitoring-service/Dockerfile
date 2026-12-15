# Étape 1 : compiler le jar avec Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src ./src
RUN mvn -q clean package -DskipTests

# Étape 2 : image légère qui ne contient que le jar
FROM eclipse-temurin:17-jre
WORKDIR /app
COPY --from=build /build/target/*.jar app.jar
EXPOSE 8082

# Dans Docker, "localhost" désigne le conteneur lui-même : les adresses de MongoDB,
# RabbitMQ et Eureka sont donc passées par variables d'environnement (docker-compose).
ENV SPRING_MONGODB_URI=mongodb://mongo:27017/najda_health_monitoring \
    SPRING_RABBITMQ_HOST=rabbitmq \
    EUREKA_CLIENT_SERVICEURL_DEFAULTZONE=http://eureka-server:8761/eureka

ENTRYPOINT ["java", "-jar", "app.jar"]
