# Etape 1 : compilation du projet avec Maven
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build

# Copie du pom.xml seul, puis telechargement des dependances
# (cette couche est reutilisee tant que le pom.xml ne change pas)
COPY pom.xml .
RUN mvn -q dependency:go-offline

# Copie des sources puis construction du jar (tests non executes)
COPY src ./src
RUN mvn -q clean package -DskipTests

# Etape 2 : image finale legere, avec seulement le JRE et le jar
FROM eclipse-temurin:17-jre
WORKDIR /app

# Recuperation du jar construit a l'etape precedente
COPY --from=build /build/target/*.jar app.jar

# Port du microservice
EXPOSE 8084

# Lancement du service
ENTRYPOINT ["java", "-jar", "app.jar"]
