FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY blockchain-node/pom.xml blockchain-node/
COPY web-app/pom.xml web-app/
RUN mvn -q -B -pl web-app -am dependency:go-offline
COPY web-app/src web-app/src
RUN mvn -q -B -pl web-app -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
COPY --from=build /build/web-app/target/app.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
