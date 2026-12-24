
import { apiRequest } from './client'

import type {
    ChatHistoryResponse,
    ChatMessage,
    ChatRequest,
} from '../types/chat'

export const chatApi = {

    getHistory(
        matchId: string,
        signal?: AbortSignal,
    ): Promise<ChatHistoryResponse> {

        return apiRequest<ChatHistoryResponse>(
            `/matches/${encodeURIComponent(matchId)}/chat`,
            {
                method: 'GET',
                signal,
            },
        )
    },

    sendMessage(
        matchId: string,
        request: ChatRequest,
        token: string,
    ): Promise<ChatMessage> {

        return apiRequest<ChatMessage>(
            `/matches/${encodeURIComponent(matchId)}/chat`,
            {
                method: 'POST',
                token,
                body: JSON.stringify(request),
            },
        )
    },
}
