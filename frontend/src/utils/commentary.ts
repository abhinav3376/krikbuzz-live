
import type {
    CommentaryMessage,
} from '../types/commentary'

export function isCommentaryMessage(
    value: unknown,
): value is CommentaryMessage {
    if (
        value === null ||
        typeof value !== 'object'
    ) {
        return false
    }

    const message =
        value as Record<string, unknown>

    return (
        message.type === 'commentary' &&
        typeof message.matchId === 'string' &&
        message.matchId.length > 0 &&
        typeof message.seq === 'number' &&
        Number.isSafeInteger(message.seq) &&
        message.seq > 0 &&
        typeof message.commentary === 'string' &&
        message.commentary.trim().length > 0 &&
        message.commentary.length <= 500 &&
        !/[\r\n]/.test(message.commentary) &&
        (
            (
                message.source === 'AI' &&
                typeof message.model === 'string' &&
                message.model.trim().length > 0
            ) ||
            (
                message.source === 'FALLBACK' &&
                message.model === null
            )
        ) &&
        typeof message.createdAt === 'string' &&
        Number.isFinite(Date.parse(message.createdAt)) &&
        typeof message.updatedAt === 'string' &&
        Number.isFinite(Date.parse(message.updatedAt))
    )
}

export function mergeCommentaryMessages(
    existing: CommentaryMessage[],
    incoming: CommentaryMessage[],
    limit: number = 100,
): CommentaryMessage[] {
    const messages =
        new Map<string, CommentaryMessage>()

    for (const message of [...existing, ...incoming]) {
        const key =
            `${message.matchId}:${message.seq}`

        const previous = messages.get(key)

        if (!previous) {
            messages.set(key, message)
            continue
        }

        if (
            previous.source === 'AI' &&
            message.source === 'FALLBACK'
        ) {
            continue
        }

        if (
            previous.source === 'FALLBACK' &&
            message.source === 'AI'
        ) {
            messages.set(key, message)
            continue
        }

        if (
            Date.parse(message.updatedAt) >=
            Date.parse(previous.updatedAt)
        ) {
            messages.set(key, message)
        }
    }

    return Array.from(messages.values())
        .sort((a, b) => a.seq - b.seq)
        .slice(-limit)
}
