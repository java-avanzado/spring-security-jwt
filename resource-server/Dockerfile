# Multi-stage build for resource-server
FROM maven:3.9.7-eclipse-temurin-21 AS build
WORKDIR /app

# Copy parent and module POMs first for better layer caching
COPY . .
COPY pom.xml ./
COPY resource-server/pom.xml resource-server/pom.xml

# Copy sources
COPY resource-server/src resource-server/src

# Build only resource-server module (and its dependencies) skipping tests
RUN mvn -q -DskipTests -pl resource-server -am package

# Runtime image
FROM eclipse-temurin:21-jre
ENV TZ=UTC
WORKDIR /

# Copy the fat jar from the builder
COPY --from=build /app/resource-server/target/*.jar /app.jar

EXPOSE 8082
# Allow overriding issuer-uri via env var in docker-compose
ENV JAVA_OPTS=""
ENTRYPOINT ["sh", "-c", "java $JAVA_OPTS -jar /app.jar"]
