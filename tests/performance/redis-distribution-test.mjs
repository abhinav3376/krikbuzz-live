async function main() {
    const response = await fetch("http://localhost:8081/api/matches");
    const matches = await response.json();
    const since = matches.find(m => m.id === "demo").lastSeq;

    const results = await Promise.all([8081, 8082].map(port =>
        new Promise(resolve => {
            const balls = [];
            const commentary = [];
            let errors = 0;
            let connected = false;

            const ws = new WebSocket(
                `ws://localhost:${port}/ws?matchId=demo&since=${since}`
            );

            ws.onopen = () => connected = true;
            ws.onerror = () => errors++;

            ws.onmessage = event => {
                const data = JSON.parse(event.data);

                if (data.type === "ball") balls.push(data.seq);
                if (data.type === "commentary") commentary.push(data.seq);
            };

            setTimeout(() => {
                ws.close();

                resolve({
                    port,
                    connected,
                    balls,
                    commentary,
                    errors,
                    duplicates: balls.length - new Set(balls).size,
                    sequenceGaps: balls.filter(
                        (seq, i) => seq !== since + i + 1
                    ).length
                });
            }, 25000);
        })
    ));

    const [a, b] = results;
    const common = a.balls.filter(seq => b.balls.includes(seq));
    const commonCommentary = [...new Set(a.commentary)]
        .filter(seq => b.commentary.includes(seq));

    console.log(JSON.stringify({
        startingSequence: since,
        instances: results,
        commonBallSequences: common.length,
        commonCommentarySequences: commonCommentary.length
    }, null, 2));
}

main().catch(error => {
    console.error(error);
    process.exitCode = 1;
});
