FROM maven:3.9-eclipse-temurin-17 AS build
WORKDIR /build
COPY pom.xml ./
RUN mvn -B -ntp dependency:go-offline
COPY src/ ./src/
RUN mvn -B -ntp verify

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
RUN addgroup -S bluemoon && adduser -S -G bluemoon bluemoon \
    && mkdir -p /app/data && chown bluemoon:bluemoon /app/data
COPY --from=build --chown=bluemoon:bluemoon /build/target/bluemoon-1.0.0.jar /app/bluemoon.jar
ENV SERVER_ADDRESS=0.0.0.0 \
    SERVER_PORT=8080 \
    TZ=Asia/Ho_Chi_Minh
USER bluemoon
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/bluemoon.jar"]
