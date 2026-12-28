# 1. Compila la app
FROM maven:3.10-eclipse-temurin-25-noble AS compilar
WORKDIR /codigo
COPY pom.xml .
RUN mvn -q dependency:go-offline
COPY src src
RUN mvn -q package -DskipTests \
 && java -Djarmode=tools -jar target/billetera-segura-*.jar extract --destination /app \
 && mv /app/billetera-segura-*.jar /app/app.jar

# 2. La enciende una vez de ensayo para guardar el trabajo del arranque (cache AOT de Java 25).
#    En el servidor gratuito baja la espera de unos 3 minutos a menos de 1.
FROM eclipse-temurin:25-jre-noble AS ensayar
RUN apt-get update && apt-get install -y --no-install-recommends postgresql curl
WORKDIR /app
COPY --from=compilar /app .
COPY docker/java.opciones .
COPY docker/ensayar.sh /ensayar.sh
RUN sh /ensayar.sh

# 3. Imagen final: solo Java y la app, sin codigo ni herramientas, y sin permisos de administrador
FROM eclipse-temurin:25-jre-noble
RUN useradd --system billetera
WORKDIR /app
COPY --from=ensayar /app .
USER billetera
ENV SPRING_PROFILES_ACTIVE=publica
ENTRYPOINT ["java", "@java.opciones", "-XX:AOTCache=app.aot", "-jar", "app.jar"]
