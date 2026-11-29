# ============================================================
# Etapa 1 (build): compila el microservicio con Maven y JDK 21.
# ============================================================
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app

# Primero solo el pom.xml: Docker guarda esta capa en cache.
# Mientras las dependencias no cambien, no se vuelven a descargar.
COPY pom.xml .
RUN mvn -B -q dependency:go-offline

# Despues el codigo fuente: si solo cambia el codigo, se reutiliza la capa anterior.
COPY src ./src
# Las pruebas no se repiten aqui: ya las ejecuta el pipeline de CI antes de construir la imagen.
RUN mvn -B -q package -DskipTests

# ============================================================
# Etapa 2 (runtime): solo el JRE y el JAR. Maven y el codigo fuente no viajan a la imagen final.
# ============================================================
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Usuario sin privilegios: si alguien compromete la app, no es root dentro del contenedor.
RUN addgroup -S app && adduser -S app -G app
COPY --from=build --chown=app:app /app/target/app.jar app.jar
USER app

# Dentro del contenedor todos los servicios escuchan en 8080 (SERVER_PORT).
ENV SERVER_PORT=8080
EXPOSE 8080

# MaxRAMPercentage ajusta la memoria de Java al limite del contenedor (deploy.resources en Swarm).
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75.0", "-jar", "app.jar"]
