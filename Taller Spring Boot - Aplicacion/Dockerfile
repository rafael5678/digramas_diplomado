# Etapa 1: compilación de todo el monolito multi-módulo con Maven y JDK 21
FROM maven:3.9.9-eclipse-temurin-21 AS build
WORKDIR /workspace

COPY . .
RUN mvn clean package -DskipTests -B

# Etapa 2: imagen de ejecución ligera con JRE 21
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

COPY --from=build /workspace/redsalud-app/target/redsalud-app-1.0.0.jar app.jar

EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
