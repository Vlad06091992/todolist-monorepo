# Этап сборки: используем чистый образ JDK 21, запускаем сборку через Wrapper
FROM eclipse-temurin:21-jdk AS builder
WORKDIR /dist
COPY . .
RUN sed -i 's/\r$//' ./gradlew && chmod +x ./gradlew
RUN ./gradlew clean build -x test

# Этап выполнения: используем минимальный образ JRE 21
FROM eclipse-temurin:21-jre as runner
WORKDIR /app
COPY --from=builder /dist/build/libs/*.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]