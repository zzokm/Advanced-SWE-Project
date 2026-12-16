# Stage 1: Build Application with Maven
FROM maven:3.9.8-eclipse-temurin-21-alpine AS builder
WORKDIR /build

# Cache Maven dependencies
COPY pom.xml .
RUN mvn dependency:go-offline -B -Dmaven.artifact.threads=2 -Dmaven.wagon.http.retryHandler.count=5 || \
    (sleep 10 && mvn dependency:go-offline -B -Dmaven.artifact.threads=1)

# Copy source and build jar
COPY src ./src
RUN mvn clean package -DskipTests -B

# Stage 2: Lightweight JRE Runtime
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Run as non-root user
RUN addgroup -S paylink && adduser -S paylink -G paylink
USER paylink

COPY --from=builder /build/target/paylink-backend-*.jar app.jar

EXPOSE 8080

HEALTHCHECK --interval=10s --timeout=5s --start-period=20s --retries=3 \
  CMD wget -q --spider http://localhost:8080/actuator/health || exit 1

ENTRYPOINT ["java", "-Djava.security.egd=file:/dev/./urandom", "-jar", "app.jar"]
