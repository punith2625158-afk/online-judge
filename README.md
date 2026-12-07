# Online Judge

Full-stack coding assessment platform (initial scaffold).

Java 21 / Spring Boot, React planned, PostgreSQL planned. This initial commit exposes a problem catalog and health endpoint. Submission execution is deliberately not enabled until an isolated worker is implemented and tested. Do not expose untrusted code execution on the API host.

## Run backend

`cd backend && mvn spring-boot:run`

GET `/api/problems` and `/actuator/health`.

## Roadmap

- Persistent problem catalog and submission queue
- Authentication and authorization
- Isolated execution worker with resource limits
- React interface, history and leaderboard
- Integration and security tests
