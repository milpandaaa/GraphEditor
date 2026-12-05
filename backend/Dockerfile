FROM maven:3.9-eclipse-temurin-21 AS build
WORKDIR /src
COPY backend/pom.xml pom.xml
COPY backend/src src
RUN mvn -q -DskipTests package

FROM eclipse-temurin:21-jre
WORKDIR /app
COPY --from=build /src/target/grapheditor-auth.jar app.jar
COPY index.html /app/frontend/index.html
COPY js /app/frontend/js
COPY img /app/frontend/img
COPY libs /app/frontend/libs
ENV FRONTEND_DIR=/app/frontend
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "/app/app.jar"]
