# Security review

Scope: source-level review of the local application, HTTP API, account and queue implementation, Docker execution worker, browser client and CI configuration. Not an independent penetration test or automated dependency audit.

## Findings and changes

| Finding | Severity | Change |
|---|---|---|
| Arbitrary code must not run in the API JVM | Critical | Separate worker; default execution disabled |
| Host access from untrusted programs | Critical | Non-root, no network or host mounts, read-only root, dropped capabilities, constrained tmpfs, CPU, memory and PID limits; residual container escape risk remains |
| User can retrieve another user's job | High | Ownership-scoped queries and regression test |
| Worker result forgery / stale claims | High | Worker bearer secret, lease and random claim token; replay rejected |
| Abandoned execution after worker crash | High | Expiring claims and maximum three attempts, then JUDGE_ERROR |
| Password exposure | High | Salted PBKDF2-HMAC-SHA256 (600k iterations); no credential logging |
| Session fixation and cross-site requests | High | Session regeneration, CSRF token, SameSite strict configuration; reject cross-site auth requests |
| Output flood and process hangs | High | Bounded pipe output, wall-clock timeout, process/container cleanup |
| SQL injection and DOM injection | High | Bound SQL parameters; render dynamic content through textContent |
| Unbounded legacy metadata writes | Medium | Single-instance hard cap of 1,000 rows |
| Oversized request and auth abuse | Medium | Known-length JSON restriction, 100k body cap and global auth throttle; not distributed or abuse-proof |
| Browser embedding and script injection | Medium | CSP, frame denial, nosniff and no-store API headers |
| Credential leakage through redirects | Medium | Worker HTTP client rejects redirects |

## Open risks

- Critical: no independently hardened sandbox, microVM or penetration test; public untrusted execution prohibited.
- High: dependency and container-image CVE audit not completed; base image tags are mutable.
- High: worker credential is powerful and shared; production needs scoped identity, TLS, secret rotation and a separate trusted execution environment.
- Medium: rate and queue caps are single-instance controls; historical jobs and account count need retention quotas, monitoring and per-account abuse controls.
- Medium: resource failure classification is approximate; Docker daemon failures may leave resources requiring operator cleanup.
- Medium: session cookie Secure is opt-in for local HTTP; mandatory TLS and Secure cookies for any non-loopback deployment.
- Medium: no formal migration system or backup/restore exercise.
- Low: fixtures are public, so this is practice rather than high-stakes assessment.

## Evidence

Existing backend and standalone judge CI succeeded in run 47867336570 before the latest security and browser changes. New regression and end-to-end tests are committed; their results must be checked separately. No independent audit certification is implied.
