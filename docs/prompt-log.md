# Prompt Log
### DevOps & CI/CD Setup (Member 4)
**Task:** Initialize Spring Boot skeleton, configure Docker/Docker Compose, and set up GitHub Actions CI pipeline.
**Prompt Summary:** Requested configuration files for Maven Checkstyle plugin, multi-stage Dockerfile for Java 17, Docker Compose with PostgreSQL, and a GitHub Actions workflow (`ci.yml`) to run linting, building, and testing on pull requests.
**Issue Encountered:** During the initial Pull Request (`feat/devops-setup`), the GitHub Actions CI pipeline failed at the `Build and Run Tests` step (`MojoFailureException`) because `PaylinkApplicationTests` attempted to load the Spring application context and connect to a PostgreSQL database that was not running in the CI environment.
**Resolution:** Added the `com.h2database:h2` dependency with `<scope>test</scope>` to `pom.xml`. This allowed Spring Boot to automatically spin up an in-memory database during test execution without requiring an external PostgreSQL instance in CI, resulting in all pipeline checks passing.
