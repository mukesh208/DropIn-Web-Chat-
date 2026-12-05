FROM maven:3.9-eclipse-temurin-17-alpine AS build
WORKDIR /app
COPY pom.xml .
RUN mkdir -p src/main/java/com/chat/webchat src/main/resources/static
COPY *.java src/main/java/com/chat/webchat/
COPY index.html clip.mp4 src/main/resources/static/
RUN mvn clean package -DskipTests

FROM eclipse-temurin:17-jre-alpine
WORKDIR /app
COPY --from=build /app/target/*.jar app.jar
EXPOSE 8080
ENTRYPOINT ["java", "-jar", "app.jar"]
