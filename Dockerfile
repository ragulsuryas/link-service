# Stage 1: build the jar. This stage is thrown away, so the final image has no Maven or JDK in it.
FROM eclipse-temurin:21-jdk-alpine AS build
WORKDIR /app

# Download dependencies first. This layer is reused until pom.xml changes, which makes rebuilds fast.
COPY .mvn/ .mvn/
COPY mvnw pom.xml ./
RUN ./mvnw -q dependency:go-offline

COPY src/ src/
RUN ./mvnw -q package -DskipTests


# Stage 2: the image that actually runs
FROM eclipse-temurin:21-jre-alpine
WORKDIR /app

# Do not run as root
RUN addgroup -S app && adduser -S app -G app
USER app

COPY --from=build /app/target/link-service-*.jar app.jar

EXPOSE 8081

# MaxRAMPercentage: size the memory from the container limit, not the whole machine.
# SerialGC: the simplest garbage collector, uses the least memory in a small container.
ENTRYPOINT ["java", "-XX:MaxRAMPercentage=75", "-XX:+UseSerialGC", "-jar", "app.jar"]
