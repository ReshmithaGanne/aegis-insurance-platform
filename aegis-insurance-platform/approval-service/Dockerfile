FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /workspace
COPY . .
RUN mvn -q -pl approval-service -am -DskipTests package
FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /workspace/approval-service/target/*.jar app.jar
ENTRYPOINT ["java","-jar","/app/app.jar"]
