# PayLink

Bill-payment and wallet backend (Spring Boot, PostgreSQL, RabbitMQ) with three mock billers.

## Run it (two commands)

    git clone https://github.com/mahmodd879/paylink-project.git
    cd paylink-project && docker compose up

The API runs on http://localhost:8080 and Swagger UI is at http://localhost:8080/swagger-ui.html.

If port 8080 is already used on your machine, set another one before starting:

    APP_PORT=8090 docker compose up

## Deploy and rollback

    bash scripts/deploy.sh      # builds, starts the stack, checks /actuator/health
    bash scripts/rollback.sh    # restores the previously deployed commit

## Tests

    mvn verify    # unit and integration tests, Checkstyle, JaCoCo gate (70%)
