FROM eclipse-temurin:21-jdk

WORKDIR /app

COPY mvnw pom.xml ./
COPY .mvn .mvn
RUN ./mvnw -B dependency:go-offline

COPY . .
RUN ./mvnw -B package -DskipTests

EXPOSE 8000

CMD ["./mvnw", "spring-boot:run"]
