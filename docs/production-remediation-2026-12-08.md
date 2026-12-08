# Production image remediation — 2026-12-08

## Evidence

Container audit run 47996172504 passed the Java execution runner and failed the API, database and gateway. The API scan reported 33 findings (24 HIGH, 9 CRITICAL). The PostgreSQL image reported 74 OS findings (73 HIGH, 1 CRITICAL), 26 Go binary findings (25 HIGH, 1 CRITICAL) and a bundled snakeoil private key. These are scanner entries, not a count of distinct exploitable defects. Caddy reported seven HIGH OS entries and two HIGH Go dependency entries. Some upstream entries lack published fixes.

Operations CI run 47996167984 passed: 100 requests at concurrency 20; 50 accepted and 50 correctly rejected; median 73 ms, p95 249.66 ms, maximum 281.21 ms. Restored 10 accounts and 50 queued jobs to a fresh database. This measures admission, not judge throughput.

## Changes

- Migrated Spring Boot 3.5.8 to 4.1.3, Spring MVC starter and modular MVC test support; migrated test JSON mapper to Jackson 3. Official release: https://spring.io/blog/2026/11/20/spring-boot-4-1-3-available-now/.
- Selected PostgreSQL 16 Alpine for the reference public deployment and integration/operations tests to reduce the Debian and Go helper footprint. This is a candidate, not a finding waiver. Local compose remains unchanged. For an existing Debian database, use logical dump and restore into a fresh volume and verify collation behavior; do not reuse its data directory across OS families.
- Built a Caddy 2.11.9 Alpine candidate with current distribution updates. Upstream compiled-in Go dependency findings cannot be fixed by apk upgrade. If still reported, use a verified patched upstream release or a reviewed replacement; do not enable public execution.
- Image scanner targets the actual candidate images, with HIGH/CRITICAL failures enabled, including unfixed vulnerabilities.
- All public execution approval gates remain closed. No CVE ignore list or severity downgrade has been introduced.

## Required follow-up

Check new CI and image scan results, including possible dependency migration regressions. Pin reviewed image digests after scan success. Full target-host review, capacity testing, deployment and independent penetration testing remain outstanding.
