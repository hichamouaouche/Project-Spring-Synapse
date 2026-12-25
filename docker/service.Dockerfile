# Image d'un microservice Java : le jar est produit par Maven (poste local ou CI) puis copié.
# Construction : docker build -f docker/service.Dockerfile --build-arg SERVICE=credit-service -t ebank-credit-service .
FROM eclipse-temurin:21-jre-alpine
ARG SERVICE
RUN addgroup -S app && adduser -S app -G app
WORKDIR /app
COPY ${SERVICE}/target/*.jar app.jar
USER app
ENTRYPOINT ["java", "-jar", "app.jar"]
