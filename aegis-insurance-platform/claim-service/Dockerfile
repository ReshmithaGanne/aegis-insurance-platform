FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn -q -pl claim-service -am -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/claim-service/target/*.jar app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
