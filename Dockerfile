# ---- build the jar ----
FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /app
COPY pom.xml .
RUN mvn -q -B dependency:go-offline
COPY src src
RUN mvn -q -B -DskipTests package

# ---- run it ----
FROM eclipse-temurin:21-jre
WORKDIR /app
RUN useradd -r -u 1001 vault && mkdir -p /data && chown vault /data
COPY --from=build /app/target/*.jar app.jar
USER vault
ENV JAVA_OPTS="-XX:MaxRAMPercentage=50"
EXPOSE 8081
ENTRYPOINT ["sh", "-c", "exec java $JAVA_OPTS -jar /app/app.jar"]
