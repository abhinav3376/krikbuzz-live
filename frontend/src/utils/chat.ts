
import type { ChatMessage } from '../types/chat'

export function isChatMessage(
    value: unknown,
): value is ChatMessage {
    if (typeof value !== 'object' || value === null) {
        return false
    }

    const message = value as Record<string, unknown>

    return (
        message.type === 'chat' &&
        typeof message.id === 'number' &&
        Number.isSafeInteger(message.id) &&
        message.id > 0 &&
        typeof message.matchId === 'string' &&
        message.matchId.length > 0 &&
        typeof message.userId === 'number' &&
        Number.isSafeInteger(message.userId) &&
        message.userId > 0 &&
        typeof message.name === 'string' &&
        typeof message.text === 'string' &&
        message.text.trim().length > 0 &&
        message.text.length <= 500 &&
        typeof message.createdAt === 'string' &&
        Number.isFinite(Date.parse(message.createdAt))
    )
}

export function mergeChatMessages(
    existing: ChatMessage[],
    incoming: ChatMessage[],
    limit = 50,
): ChatMessage[] {
    const messages = new Map<number, ChatMessage>()

    for (const message of existing) {
        messages.set(message.id, message)
    }

    for (const message of incoming) {
        messages.set(message.id, message)
    }

    return Array.from(messages.values())
        .sort((a, b) => a.id - b.id)
        .slice(-limit)
}
