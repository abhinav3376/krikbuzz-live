import type { InningsSummary } from '../types/summary'

export function isInningsSummary(
    value: unknown,
): value is InningsSummary {
    if (
        value === null ||
        typeof value !== 'object'
    ) {
        return false
    }

    const summary = value as Record<string, unknown>

    return (
        summary.type === 'innings_summary' &&

        typeof summary.matchId === 'string' &&
        summary.matchId.length > 0 &&

        typeof summary.inningsId === 'number' &&
        Number.isSafeInteger(summary.inningsId) &&
        summary.inningsId > 0 &&

        typeof summary.cycleNumber === 'number' &&
        Number.isSafeInteger(summary.cycleNumber) &&
        summary.cycleNumber > 0 &&

        (
            summary.inningsNumber === 1 ||
            summary.inningsNumber === 2
        ) &&

        typeof summary.battingTeam === 'string' &&
        summary.battingTeam.trim().length > 0 &&

        typeof summary.bowlingTeam === 'string' &&
        summary.bowlingTeam.trim().length > 0 &&

        Array.isArray(summary.highlights) &&
        summary.highlights.length === 3 &&

        summary.highlights.every(
            highlight =>
                typeof highlight === 'string' &&
                highlight.trim().length > 0 &&
                highlight.length <= 500,
        ) &&

        (
            (
                summary.source === 'AI' &&
                typeof summary.model === 'string' &&
                summary.model.trim().length > 0
            ) ||
            (
                summary.source === 'FALLBACK' &&
                summary.model === null
            )
        ) &&

        typeof summary.createdAt === 'string' &&
        Number.isFinite(Date.parse(summary.createdAt)) &&

        typeof summary.updatedAt === 'string' &&
        Number.isFinite(Date.parse(summary.updatedAt))
    )
}

export function mergeInningsSummaries(
    existing: InningsSummary[],
    incoming: InningsSummary[],
    limit: number = 10,
): InningsSummary[] {
    if (!Number.isSafeInteger(limit) || limit < 1) {
        throw new Error('Invalid innings summary limit.')
    }

    const summaries = new Map<number, InningsSummary>()

    for (const summary of [...existing, ...incoming]) {
        const previous = summaries.get(summary.inningsId)

        if (!previous) {
            summaries.set(summary.inningsId, summary)
            continue
        }

        if (
            previous.source === 'AI' &&
            summary.source === 'FALLBACK'
        ) {
            continue
        }

        if (
            previous.source === 'FALLBACK' &&
            summary.source === 'AI'
        ) {
            summaries.set(summary.inningsId, summary)
            continue
        }

        if (
            Date.parse(summary.updatedAt) >=
            Date.parse(previous.updatedAt)
        ) {
            summaries.set(summary.inningsId, summary)
        }
    }

    return Array.from(summaries.values())
        .sort(
            (first, second) =>
                second.cycleNumber - first.cycleNumber ||
                second.inningsNumber - first.inningsNumber ||
                second.inningsId - first.inningsId,
        )
        .slice(0, limit)
}