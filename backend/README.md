# Backend

The weather API, built with Spring Boot and SQLite.

## Running it

With Java 21 or newer (the Maven wrapper downloads Maven for you):

```bash
./mvnw spring-boot:run
./mvnw test
```

Or with Docker:

```bash
docker compose up --build
docker compose run --rm api ./mvnw test
```

The API runs on http://localhost:8000.

## Endpoints

| Endpoint                                   | What it does                            |
| ------------------------------------------ | --------------------------------------- |
| `GET /weather?city=Prague,CZ&units=metric` | Current weather for a city              |
| `GET /cities`                              | Saved cities with their current weather |
| `POST /cities`                             | Save a city                             |
| `DELETE /cities/{id}?token=...`            | Remove a saved city                     |
| `GET /health`                              | Health check                            |
