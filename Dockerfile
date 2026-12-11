# Сборка из корня репозитория (если хостинг ищет Dockerfile в корне).
# Тот же образ, что и library-api/Dockerfile, только пути — от корня.
FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /app
COPY library-api/pom.xml .
RUN mvn -q dependency:go-offline
COPY library-api/src ./src
RUN mvn -q clean package -DskipTests

FROM eclipse-temurin:17-jre
WORKDIR /app
RUN useradd --system --uid 1001 app
COPY --from=build /app/target/*.jar app.jar
USER app
EXPOSE 8080
ENV JAVA_OPTS="-XX:MaxRAMPercentage=75 -XX:+UseSerialGC -Xss512k"
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar app.jar"]
