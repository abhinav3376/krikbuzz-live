
import type { Ball, Match } from '../types/match'
import type { PredictionBucket } from '../types/prediction'

export interface PredictionWindow {
    cycleNumber: number
    innings: number
    over: number
}

export const PREDICTION_BUCKETS: {
    value: PredictionBucket
    label: string
    description: string
}[] = [
    {
        value: '0-5',
        label: '0–5',
        description: 'Quiet over',
    },
    {
        value: '6-10',
        label: '6–10',
        description: 'Balanced over',
    },
    {
        value: '11+',
        label: '11+',
        description: 'Big over',
    },
]

export function getPredictionWindow(
    match: Match,
    balls: Ball[],
): PredictionWindow | null {
    if (match.status !== 'LIVE') {
        return null
    }

    const currentOver =
        Math.floor(match.legalBalls / 6) + 1

    if (currentOver > match.oversPerInnings) {
        return null
    }

    const latestBall = balls.at(-1)

    if (match.lastSeq > 0) {
        if (
            !latestBall ||
            latestBall.seq !== match.lastSeq
        ) {
            return null
        }
    }

    const currentOverStarted =
        match.legalBalls % 6 !== 0 ||
        balls.some(
            ball =>
                ball.cycleNumber === match.cycleNumber &&
                ball.innings === match.innings &&
                ball.over === currentOver,
        )

    const eligibleOver = currentOverStarted
        ? currentOver + 1
        : currentOver

    if (eligibleOver > match.oversPerInnings) {
        return null
    }

    return {
        cycleNumber: match.cycleNumber,
        innings: match.innings,
        over: eligibleOver,
    }
}

export function getPredictionKey(
    matchId: string,
    window: PredictionWindow,
): string {
    return [
        matchId,
        window.cycleNumber,
        window.innings,
        window.over,
    ].join(':')
}

export function getBucketForRuns(
    runs: number,
): PredictionBucket {
    if (runs <= 5) {
        return '0-5'
    }

    if (runs <= 10) {
        return '6-10'
    }

    return '11+'
}
