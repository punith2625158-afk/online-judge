# Public execution release candidate

This reference deployment is gated, not an approved production service. Never turn on execution merely because the code compiles. Public means authenticated external users under quotas, not unlimited arbitrary execution.

## Architecture

- Internet-facing Caddy TLS gateway, with public browser origin.
- Spring Boot API and PostgreSQL on a private container network; database and API do not publish host ports.
- A distinct worker-only HTTPS hostname restricted by source IP/CIDR and bearer credential.
- Dedicated disposable worker VM, not colocated with the database or API. Each compile/run uses the explicitly selected gVisor runsc runtime, no network, no host mounts, non-root, read-only root and finite resource/output limits.
- Public worker pins its local runner image ID and performs a real Java smoke test before claiming jobs. No runc fallback.
- Worker runtime header is a protocol compatibility check, not a remote attestation or proof of isolation. The worker and its provisioning are trusted.

## Provisioning (execution disabled)

1. Provision a control-plane Linux host with Docker Compose and a separate disposable worker Linux VM (Linux 5.6+; follow current gVisor requirements).
2. Configure two distinct DNS names, and a fixed worker egress IP; restrict worker ingress at the firewall. Do not allow direct database/API access. If a CDN or proxy is inserted, reassess source-IP enforcement; the sample assumes direct connections.
3. Copy deploy/.env.example to deploy/.env, set the hostnames/CIDR, generate an independent strong database password and keep execution disabled. Protect the env file and do not commit secrets.
4. Run docker compose --env-file deploy/.env -f deploy/compose.public.yaml up -d --build. Verify TLS, cookie attributes, rejected cross-origin requests and blocked worker paths on the public hostname.
5. On a disposable worker VM install Docker and gVisor from the official instructions: https://gvisor.dev/docs/user_guide/install/. Review https://gvisor.dev/docs/user_guide/production/. Keep host/kernel/runtime and image patched, restrict outbound access to the worker gateway and necessary update endpoints, disable access to cloud metadata and other private services. Docker daemon access is privileged; do not grant it to submissions.
6. Build the runner from a reviewed commit: docker build -t online-judge-runner:local judge. Obtain the local immutable image ID via docker image inspect --format '{{.Id}}' online-judge-runner:local. Verify image provenance and scan it. Run python3 tests/runsc_smoke.py on the target worker VM.
7. Store JUDGE_PUBLIC_MODE=true, JUDGE_RUNNER_IMAGE=<reviewed image ID>, JUDGE_API=https://<worker hostname>, and a random 64-hex-character JUDGE_WORKER_KEY in a protected worker environment. Use a supervised service under a dedicated account; no secret or Docker socket is mounted into the sandbox.

## Hardened replacement candidate (not yet approved)

The upgraded Spring Boot API and execution runner passed image scan 47996623884. The Alpine database still had findings in its bundled gosu executable; the Caddy candidate still had two HIGH Go dependency findings (including one without a reported fix). The replacement candidate in compose.hardened.yaml uses the Alpine su-exec package instead of gosu and an NGINX gateway instead of Caddy. It requires externally managed certificates. Do not migrate until [candidate CI](https://github.com/punith2625158-afk/online-judge/actions/workflows/hardened-candidates.yml) passes and target-host review is complete.

Provide a protected JUDGE_CERT_DIRECTORY containing public/fullchain.pem, public/privkey.pem, worker/fullchain.pem and worker/privkey.pem. These must be valid certificates for the distinct hostnames, managed and renewed by the operator; never commit keys. Keep execution disabled and use:
    
    docker compose --env-file deploy/.env -f deploy/compose.public.yaml -f deploy/compose.hardened.yaml up -d --build

Use a fresh volume and logical dump/restore for changes of database OS family. The override requires a recent Docker Compose supporting !override. NGINX candidate tests check actual TLS routing, worker denial, same-origin requests, secure cookies and database writes, and scan the exact built replacement image types. Production cert renewal, secret rotation and image digest pinning still require operator verification.

Public mode now refuses new jobs until a runtime-compatible authenticated worker has contacted the API within the preceding five minutes. This is an availability signal, not cryptographic attestation. Local mode refuses non-loopback binding. API request threads, connection pool and shutdown time are bounded.

## Release gate (must be reviewed before enabling)

- [ ] Latest backend, browser, gVisor and deployment validation CI green.
- [ ] Dedicated control-plane and worker hosts provisioned; target runtime tests pass.
- [ ] Verify gateway route restrictions, firewall, TLS and secret rotation on target.
- [ ] Independent sandbox/host security review and penetration test; no unresolved critical/high findings.
- [ ] Full resolved dependency, runner/base image and host/runtime vulnerability audit; documented remediation.
- [ ] Load and abuse testing; establish capacity, per-user budgets, incident response, monitoring, alerts and rollback.
- [ ] Backup/restore exercise, privacy/retention policy and consent/terms for user code.
- [ ] Review image digests, package versions and deployment changes with an operator.

Only after these checks may a responsible operator set JUDGE_PUBLIC_RELEASE_APPROVED=true and JUDGE_EXECUTION_ENABLED=true on the control plane, configure the same worker key on both sides, and start the supervised worker. The flag is manual approval, not automatic certification. Immediately disable execution if sandbox or infrastructure health is uncertain.

## Current constraints

Single control-plane instance; global auth throttle, 50 jobs per user per rolling day, 5 active jobs per user, 100 active total, 1,000 historical jobs per user and 10,000 historical jobs total, 10,000 registered accounts. Hard historical caps require operator archiving/retention. Queued jobs older than 15 minutes and exhausted leases are swept every 60 seconds while the API is running, as well as on submission/claim. Historical terminal metadata is still retained until operator archiving. Sessions are in-memory. No HA, external monitoring, independent audit or live deployment has been performed. The provided Compose file is a reference configuration; mutable image tags must be replaced with reviewed digests before production. gVisor is a defense-in-depth boundary, not proof that escape is impossible.

## Automated release evidence

- [Public readiness CI](https://github.com/punith2625158-afk/online-judge/actions/workflows/public-readiness.yml): gVisor execution and deployment configuration.
- [Operations readiness CI](https://github.com/punith2625158-afk/online-judge/actions/workflows/operations.yml): bounded 100-request admission test and fresh-database restore.
- [Container image audit](https://github.com/punith2625158-afk/online-judge/actions/workflows/image-audit.yml): API, runner, PostgreSQL and gateway images; HIGH/CRITICAL findings fail the job. Review actual logs and scan coverage.
- [Dependency audit](https://github.com/punith2625158-afk/online-judge/actions/workflows/dependency-audit.yml): manifest vulnerability scan. Verify resolved dependencies and scan coverage separately.
- [Backend CI](https://github.com/punith2625158-afk/online-judge/actions/workflows/ci.yml): application and browser integration.

These automated checks are not substitutes for target-host security testing, monitored service capacity, encrypted off-host backups, or an independent audit. The admission test does not measure execution throughput.

## Emergency stop

Set JUDGE_EXECUTION_ENABLED=false and JUDGE_PUBLIC_RELEASE_APPROVED=false, recreate the API container, stop the worker service, revoke/rotate the worker key, quarantine the worker VM and preserve incident evidence. Re-enable only after a review.
