# Online Judge

A local-first coding practice platform with a responsive interactive workspace, Java 21 / Spring Boot REST API, and PostgreSQL submission metadata storage.

[![Backend CI](https://github.com/punith2625158-afk/online-judge/actions/workflows/ci.yml/badge.svg)](https://github.com/punith2625158-afk/online-judge/actions/workflows/ci.yml)

## Features

- Searchable problem catalog with example input and output.
- Responsive three-panel coding workspace with light and dark themes.
- Independent in-session editor drafts, reset and Ctrl/Cmd+Enter submission.
- Submission metadata persistence, session history and status retrieval.
- Parameterized SQL, input validation and seven backend tests authored.

**Execution boundary:** this release does not compile or execute user code. Submitted source is discarded; only metadata is stored. All submissions return NOT_EVALUATED. No leaderboard, authentication, or production isolation is implemented. Do not expose the service publicly.

## Run locally

Prerequisites: Java 21, Maven, Docker Compose.

1. Copy .env.example to .env and choose a local development password.
2. Run docker compose up -d db.
3. Export JUDGE_DB_PASSWORD in the shell to the same value (PowerShell: $env:JUDGE_DB_PASSWORD = 'your-local-password').
4. Run cd backend then mvn spring-boot:run.
5. Open http://127.0.0.1:8080.

The API binds to loopback by default. The static UI is served by Spring Boot, no Node installation required. The Compose configuration starts only PostgreSQL.

## API

| Method | Path | Description |
|---|---|---|
| GET | /api/problems | Problem catalog |
| POST | /api/submissions | Record Java submission metadata |
| GET | /api/submissions/{id} | Retrieve submission status |
| GET | /actuator/health | Service health |

## Architecture

Browser workspace → Spring Boot controllers → JDBC → PostgreSQL

The planned judge worker must run outside the web server with strong isolation, no network access, strict resource and output limits, and independent fault-injection tests.

## Testing

Run mvn -B verify from backend. Integration tests use H2 in PostgreSQL compatibility mode; actual PostgreSQL and browser behavior require separate validation. GitHub Actions is configured, but consult the Actions tab for confirmed results.

## Experimental local judge

A separate Docker-based Java evaluator is available in [judge/](judge/README.md). It contains 15 public test cases for three problems, resource limits, verdict comparison and CI smoke tests. It is not connected to the web API and is not approved for hostile submissions. Run it only on a dedicated disposable Linux worker.

## Roadmap

- [x] Problem catalog, submission API and persistent metadata
- [x] Interactive responsive frontend
- [x] Backend test suite and CI configuration
- [x] Experimental local execution CLI and verdict generation
- [ ] Worker/API integration and hardened isolation
- [ ] Authentication, per-user history, leaderboard
- [ ] PostgreSQL integration and browser end-to-end tests
- [ ] Secure deployment
