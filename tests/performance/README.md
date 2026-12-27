# Performance benchmarks

[Results and methodology](../../docs/PERFORMANCE.md)

The scripts in this directory were preserved from the development session. They use Node.js 24's built-in fetch and WebSocket APIs and require no npm dependencies. Run only against services you own or have explicit permission to test. Both tests observe a running simulated match; neither creates deliveries.

## 1. Public production workload

From the repository root:

```powershell
node --check tests/performance/production-load-test.mjs
node tests/performance/production-load-test.mjs
```

The preserved script hardcodes the current project HTTPS URL, match ID `demo`, 50 concurrent clients, 20 future consecutive deliveries per client, and a 120,000 ms timeout. It waits for all clients to connect before choosing the monitored sequence range.

Expected: 1,000 deliveries; zero missing, duplicates, ordering errors, unexpected disconnects, WebSocket errors or invalid latency samples; every measured latency below 1,000 ms. A passing run reports JSON with `result: "PASS"` and exits with code 0. The script exits nonzero on failure.

The production script's WebSocket URL replacement expects an HTTPS base URL. Do not use an HTTP target without adapting the URL conversion (e.g. `BASE.replace(/^http/, "ws")`). For testing another authorized HTTPS deployment, use a local copy and change the BASE constant; the original evidence corresponds to the preserved default. Do not intentionally weaken the acceptance criteria.

### Same-VM production-path diagnostic

A temporary Dockerized Node runtime can run the same script from a Linux VM when the script is available on that VM, without installing Node on the host:

```sh
docker pull node:24-alpine
docker run --rm -i --network host node:24-alpine node --input-type=module - < tests/performance/production-load-test.mjs
```

Run from the repository root **on the production VM**, not an unrelated Cloud Shell host. The observed successful run used Azure VM Run Command to start the container and streamed equivalent script content to its stdin; only the URL conversion had been generalized, which produces the same WSS URL for the HTTPS target. The container is removed after execution. The image may remain cached.

This run keeps the application and test client on the shared VM wall clock, while still targeting the production HTTPS endpoint. It does not reproduce the external user's internet path.

### Windows clipboard capture

```powershell
$output = node tests/performance/production-load-test.mjs 2>&1
$code = $LASTEXITCODE
$output
@($output; "Exit code: $code") | Out-String -Width 4096 | Set-Clipboard
```

Record the test date, environment, runtime, target and complete JSON output. The wall-clock latency formula is susceptible to cross-machine clock skew: report the raw result and uncertainty rather than applying an unverified correction.

## 2. Local two-replica Redis diagnostic

Requirements:

- Two backend instances accessible at `http://localhost:8081` and `http://localhost:8082`.
- Both use the same PostgreSQL database and Redis Pub/Sub configuration.
- Only one active match simulator; match `demo` continuously producing balls.
- Appropriate commentary processing/notification configuration for the scenario.

Run from the repository root:

```sh
node --check tests/performance/redis-distribution-test.mjs
node tests/performance/redis-distribution-test.mjs
```

The preserved script retrieves the initial sequence, connects one client per instance and observes ball and commentary events for 25 seconds. It reports observed sequences, connection status, WebSocket errors, ball duplicates/gaps and common sequences. It is a diagnostic reporter, not a strict automated PASS/FAIL harness: inspect its JSON and compare both instances.

For outage and recovery validation, use a separate local test deployment. Observe steady-state delivery, temporarily make Redis unavailable only in that controlled environment, repeat the test, restore Redis and repeat again. Verify that both clients keep receiving contiguous ball sequences, remote transient notifications may degrade, and the subscriber recovers without app restart. Compare with the recorded results in the performance report.

## 3. Integrity and reproducibility

The original retrieved scripts passed Node.js syntax checks and matched their temporary-file copies by SHA-256:

| Script | SHA-256 |
|---|---|
| Production load test | `2F57AAD4516D30B65E3CE95E63FFE98E6D94EB564934565370FCA1D5186EA6D5` |
| Redis distribution test | `52D1DAE9E18E673B3BDAE647BC89CA2A51B3C6EF365F876C31760A7D4F3A2B50` |

These are the original Windows file bytes; Git line-ending normalization or deliberate edits may change the file hash. The benchmark scripts have not been rewritten as part of the documentation update.

Relevant backend integration tests are in `backend/src/test/java/com/krikbuzz/live/websocket/` and `backend/src/test/java/com/krikbuzz/live/redis/`.
