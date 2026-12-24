
import { apiRequest } from './client'

import type {
    CommentaryHistoryResponse,
} from '../types/commentary'

export const commentaryApi = {
    getHistory(
        matchId: string,
        signal?: AbortSignal,
        limit: number = 100,
    ): Promise<CommentaryHistoryResponse> {
        const params = new URLSearchParams({
            limit: String(limit),
        })

        return apiRequest<CommentaryHistoryResponse>(
            `/matches/${encodeURIComponent(matchId)}/commentary?${params}`,
            {
                method: 'GET',
                signal,
            },
        )
    },
}
