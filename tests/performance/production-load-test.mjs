const BASE = "https://krikbuzz-live-abhinav.indiasouthcentral.cloudapp.azure.com";
const CLIENTS = 50;
const DELIVERIES = 20;
const TIMEOUT = 120000;

const sockets = [];
const latencies = [];

let duplicates = 0;
let orderingErrors = 0;
let disconnects = 0;
let socketErrors = 0;
let invalidLatencies = 0;
let finished = false;

const states = Array.from({ length: CLIENTS }, () => ({
    seen: new Set(),
    last: null
}));

async function getSequence() {
    const response = await fetch(`${BASE}/api/matches`);
    if (!response.ok) throw new Error(`HTTP ${response.status}`);
    const matches = await response.json();
    return matches.find(m => m.id === "demo").lastSeq;
}

function percentile(values, p) {
    if (!values.length) return null;
    return values[Math.ceil(values.length * p) - 1];
}

async function main() {
    const since = await getSequence();
    let start = null;
    let end = null;
    let connected = 0;

    console.log(`Target: ${BASE}`);
    console.log(`Connecting ${CLIENTS} clients...`);
    console.log(`Initial sequence: ${since}`);

    await new Promise((resolve, reject) => {
        const timer = setTimeout(() => {
            finished = true;
            resolve();
        }, TIMEOUT);

        for (let i = 0; i < CLIENTS; i++) {
            const ws = new WebSocket(
                `${BASE.replace("https:", "wss:")}/ws?matchId=demo&since=${since}`
            );

            sockets.push(ws);

            ws.addEventListener("open", async () => {
                connected++;

                if (connected === CLIENTS) {
                    try {
                        start = (await getSequence()) + 2;
                        end = start + DELIVERIES - 1;

                        console.log(`All ${CLIENTS} clients connected`);
                        console.log(`Testing sequences ${start} to ${end}`);
                    } catch (error) {
                        clearTimeout(timer);
                        reject(error);
                    }
                }
            });

            ws.addEventListener("message", event => {
                const receivedAt = Date.now();

                if (finished || start === null) return;

                let ball;

                try {
                    ball = JSON.parse(event.data);
                } catch {
                    return;
                }

                if (ball.type !== "ball") return;
                if (ball.seq < start || ball.seq > end) return;

                const state = states[i];

                if (state.seen.has(ball.seq)) {
                    duplicates++;
                    return;
                }

                if (state.last !== null && ball.seq <= state.last) {
                    orderingErrors++;
                }

                state.last = ball.seq;
                state.seen.add(ball.seq);

                const latency = receivedAt - Date.parse(ball.createdAt);

                if (Number.isFinite(latency) && latency >= 0) {
                    latencies.push(latency);
                } else {
                    invalidLatencies++;
                }

                if (states.every(s => s.seen.size === DELIVERIES)) {
                    finished = true;
                    clearTimeout(timer);
                    resolve();
                }
            });

            ws.addEventListener("error", () => {
                if (!finished) socketErrors++;
            });

            ws.addEventListener("close", () => {
                if (!finished) disconnects++;
            });
        }
    });

    const expected = CLIENTS * DELIVERIES;
    const actual = states.reduce((n, s) => n + s.seen.size, 0);
    const missing = expected - actual;

    latencies.sort((a, b) => a - b);

    const average = latencies.length
        ? latencies.reduce((a, b) => a + b, 0) / latencies.length
        : null;

    const underOneSecond = latencies.filter(v => v < 1000).length;

    const passed =
        connected === CLIENTS &&
        actual === expected &&
        duplicates === 0 &&
        orderingErrors === 0 &&
        disconnects === 0 &&
        socketErrors === 0 &&
        invalidLatencies === 0 &&
        underOneSecond === expected;

    console.log(JSON.stringify({
        clientsRequested: CLIENTS,
        clientsConnected: connected,
        firstSequence: start,
        lastSequence: end,
        expectedDeliveries: expected,
        receivedDeliveries: actual,
        missingDeliveries: missing,
        duplicateDeliveries: duplicates,
        orderingErrors,
        unexpectedDisconnects: disconnects,
        websocketErrors: socketErrors,
        invalidLatencies,
        averageLatencyMs: average === null ? null : Number(average.toFixed(2)),
        p50LatencyMs: percentile(latencies, 0.50),
        p95LatencyMs: percentile(latencies, 0.95),
        p99LatencyMs: percentile(latencies, 0.99),
        maximumLatencyMs: latencies.length ? latencies.at(-1) : null,
        deliveriesUnderOneSecond: underOneSecond,
        underOneSecondPercent: Number((underOneSecond / expected * 100).toFixed(2)),
        result: passed ? "PASS" : "FAIL"
    }, null, 2));

    process.exitCode = passed ? 0 : 1;
}

try {
    await main();
} catch (error) {
    console.error(error);
    process.exitCode = 1;
} finally {
    finished = true;
    for (const ws of sockets) ws.close();
}
