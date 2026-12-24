
import type { Ball } from '../types/match'

const EXTRA_TYPES = new Set([
    'NONE',
    'WIDE',
    'NO_BALL',
    'BYE',
    'LEG_BYE',
])

function isNonNegativeInteger(value: unknown): value is number {
    return (
        typeof value === 'number' &&
        Number.isSafeInteger(value) &&
        value >= 0
    )
}

function isPositiveInteger(value: unknown): value is number {
    return isNonNegativeInteger(value) && value > 0
}

export function isBall(value: unknown): value is Ball {
    if (typeof value !== 'object' || value === null) {
        return false
    }

    const ball = value as Record<string, unknown>

    return (
        ball.type === 'ball' &&
        typeof ball.matchId === 'string' &&
        isPositiveInteger(ball.seq) &&
        isPositiveInteger(ball.cycleNumber) &&
        (ball.innings === 1 || ball.innings === 2) &&
        isPositiveInteger(ball.over) &&
        isPositiveInteger(ball.deliveryNumber) &&
        typeof ball.batter === 'string' &&
        typeof ball.bowler === 'string' &&
        isNonNegativeInteger(ball.batterRuns) &&
        isNonNegativeInteger(ball.extraRuns) &&
        isNonNegativeInteger(ball.totalRuns) &&
        ball.totalRuns === ball.batterRuns + ball.extraRuns &&
        typeof ball.extraType === 'string' &&
        EXTRA_TYPES.has(ball.extraType) &&
        typeof ball.isLegal === 'boolean' &&
        typeof ball.isWicket === 'boolean' &&
        (
            ball.dismissedPlayer === null ||
            typeof ball.dismissedPlayer === 'string'
        ) &&
        isNonNegativeInteger(ball.scoreAfter) &&
        isNonNegativeInteger(ball.wicketsAfter) &&
        ball.wicketsAfter <= 10 &&
        isNonNegativeInteger(ball.legalBallsAfter) &&
        typeof ball.overs === 'string' &&
        typeof ball.runRate === 'number' &&
        Number.isFinite(ball.runRate) &&
        ball.runRate >= 0 &&
        typeof ball.createdAt === 'string' &&
        Number.isFinite(Date.parse(ball.createdAt))
    )
}

export function getBallLabel(ball: Ball): string {
    if (ball.isWicket) {
        return 'W'
    }

    switch (ball.extraType) {
        case 'WIDE':
            return ball.totalRuns === 1
                ? 'Wd'
                : `${ball.totalRuns}Wd`

        case 'NO_BALL':
            return ball.totalRuns === 1
                ? 'Nb'
                : `${ball.totalRuns}Nb`

        case 'BYE':
            return `${ball.extraRuns}B`

        case 'LEG_BYE':
            return `${ball.extraRuns}Lb`

        default:
            return String(ball.batterRuns)
    }
}

export function getBallCategory(
    ball: Ball,
): 'wicket' | 'boundary' | 'extra' | 'dot' | 'normal' {
    if (ball.isWicket) {
        return 'wicket'
    }

    if (ball.extraType !== 'NONE') {
        return 'extra'
    }

    if (ball.batterRuns === 4 || ball.batterRuns === 6) {
        return 'boundary'
    }

    if (ball.totalRuns === 0) {
        return 'dot'
    }

    return 'normal'
}

export function getBallDescription(ball: Ball): string {
    if (ball.isWicket) {
        return `Wicket! ${ball.dismissedPlayer ?? ball.batter} is dismissed.`
    }

    switch (ball.extraType) {
        case 'WIDE':
            return `${ball.bowler} concedes ${ball.extraRuns} wide run(s).`

        case 'NO_BALL':
            return `No ball from ${ball.bowler}. ${ball.totalRuns} run(s) added.`

        case 'BYE':
            return `${ball.extraRuns} bye run(s) added to the score.`

        case 'LEG_BYE':
            return `${ball.extraRuns} leg bye run(s) added to the score.`
    }

    switch (ball.batterRuns) {
        case 0:
            return `Dot ball. ${ball.bowler} to ${ball.batter}, no run.`

        case 1:
            return `${ball.batter} takes a single.`

        case 2:
            return `${ball.batter} scores two runs.`

        case 3:
            return `${ball.batter} scores three runs.`

        case 4:
            return `FOUR! ${ball.batter} scores a boundary.`

        case 6:
            return `SIX! ${ball.batter} scores a maximum.`

        default:
            return `${ball.batter} scores ${ball.batterRuns} runs.`
    }
}
