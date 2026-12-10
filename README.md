# Online Judge

A Java coding-practice app with a responsive browser editor and a Spring Boot API. The full local stack uses PostgreSQL for durable job claims and a separate Python worker for Docker-based judging.

[![CI](https://github.com/punith2625158-afk/online-judge/actions/workflows/ci.yml/badge.svg)](https://github.com/punith2625158-afk/online-judge/actions/workflows/ci.yml)

## Try the live preview

**[Open Online Judge](https://online-judge-production-8c798a73.up.railway.app/)** · [Verified browser and backend checks](https://github.com/punith2625158-afk/online-judge/actions/runs/48563002349)

Pick a problem, edit its Java template, and use **Reference output** to check a custom input. For the sum problem, try `2 3`; the reference result is `5`. You can also download your edited Java file.

The preview offers 12 problems and does **not** compile or execute submitted code. The fixed-algorithm reference output is not a verdict on your code. Run the full judge locally with trusted fixtures only.

## Features

- Searchable problem catalog with topics, difficulty filters and hints; twelve problems and sixty public fixtures.
- Interactive responsive workspace, line numbers, cursor metrics, tab indentation, theme toggle, editor drafts and Java file export.
- Account registration and sign-in, salted PBKDF2 password hashes, session cookies and CSRF token.
- Persistent job queue, lease-based claims and bounded retries.
- Per-account submission history, live verdict polling and distinct-problem leaderboard.
- Separate Python worker and constrained Docker runner; Java compilation, time and output limits.
- Unit tests, worker smoke tests, PostgreSQL/HTTP integration and Chromium test configuration.

- Guest reference-output calculator using fixed algorithms, not user-code execution.
- Self-tracked reviewed problems stored on the current browser; not verified solves.

## Architecture

Browser → Spring Boot API → PostgreSQL job queue ← authenticated Python worker → disposable Docker containers.

The API never executes submitted source. Jobs retain source only until a terminal result or exhausted lease retries. A random claim token prevents stale or repeated results. Source is never returned in user-facing history.

## Local development (trusted code only)

Prerequisites: Java 21, Maven, Docker Compose; Linux and Python 3.11+ for the runner. Use a disposable development machine or VM. Do not execute hostile code on your laptop or expose this app to the internet.

1. Copy .env.example to .env and replace the database password.
2. Run docker compose up -d db.
3. In the shell, set JUDGE_DB_PASSWORD to that password.
4. From backend, run mvn spring-boot:run.
5. Open http://127.0.0.1:8080. The app defaults to execution disabled.
6. For trusted local execution only, stop the app, generate a random worker secret (python3 -c 'import secrets; print(secrets.token_hex(32))'), set JUDGE_WORKER_KEY to it in both API and worker environments, set JUDGE_EXECUTION_ENABLED=true in the API environment, and restart the API. From the repository root run docker build -t online-judge-runner:local judge then python3 judge/worker.py in a separate terminal. Sign in again after changing execution settings.

On Windows set environment variables using PowerShell's $env:NAME syntax. The worker uses Linux pipe selectors; use Linux or WSL2. Do not commit credentials.

## Testing

- Backend: cd backend && mvn -B verify
- Evaluator: python3 -m unittest discover -s judge -v
- Worker smoke: see judge/README.md
- Full integration: see .github/workflows/ci.yml and tests/

Check Actions for actual results; a configured test is not a passed test.

## Public release candidate

See [deployment and release gate](deploy/README.md). Public mode requires HTTPS, secure cookies, explicit release approval and a separately provisioned gVisor worker. The worker pins the image by immutable local ID and refuses to claim work if runsc or its Java smoke test fails. Public execution is disabled by default. The live preview is separate and keeps submitted-code execution disabled. No independent security approval is claimed.

## Limitations

The tested local MVP and the gated public release candidate are not a verified public multi-tenant service. Docker isolation is not sufficient assurance against hostile code. Session and admission limits assume a single API instance. Test fixtures are public. The UI uses native JavaScript/CSS rather than React. No production deployment of the execution service, independent penetration test, distributed rate limiting, formal verification, or full dependency vulnerability assessment is claimed. See [security review](docs/security-review.md).
