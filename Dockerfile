# Build stage
FROM eclipse-temurin:21-jdk-alpine AS builder
WORKDIR /app
COPY .mvn .mvn
COPY mvnw pom.xml ./
RUN chmod +x mvnw
RUN ./mvnw dependency:go-offline -B
COPY src src
RUN ./mvnw package -DskipTests -B

# Runtime stage
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Alpine ships no timezone database. HuddleReminderScheduler does hour-of-day
# math (early-morning < 8 AM, evening >= 8 PM) against the JVM default zone —
# without tzdata + TZ the JVM falls back to UTC and the reminder windows break.
# Gullygram is India-only, so the zone is fixed at build time.
RUN apk add --no-cache tzdata
ENV TZ=Asia/Kolkata

COPY --from=builder /app/target/*.jar app.jar

# Add non-root user for security
RUN addgroup -S spring && adduser -S spring -G spring
RUN mkdir uploads && chown spring:spring uploads
USER spring:spring

EXPOSE 8080

ENTRYPOINT ["java", "-jar", "-Dspring.profiles.active=prod", "app.jar"]
