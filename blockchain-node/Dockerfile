FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /build
COPY pom.xml .
COPY blockchain-node/pom.xml blockchain-node/
COPY web-app/pom.xml web-app/
RUN mvn -q -B -pl blockchain-node -am dependency:go-offline
COPY blockchain-node/src blockchain-node/src
RUN mvn -q -B -pl blockchain-node -am package -DskipTests

FROM eclipse-temurin:21-jre
WORKDIR /app
RUN apt-get update && apt-get install -y --no-install-recommends curl && rm -rf /var/lib/apt/lists/*
COPY --from=build /build/blockchain-node/target/app.jar app.jar
ENTRYPOINT ["java", "-jar", "app.jar"]
