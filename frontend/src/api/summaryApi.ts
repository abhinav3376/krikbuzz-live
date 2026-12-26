import { apiRequest } from './client'

import type {
    InningsSummaryHistoryResponse,
} from '../types/summary'

export const summaryApi = {
    getHistory(
        matchId: string,
        signal?: AbortSignal,
        limit: number = 10,
    ): Promise<InningsSummaryHistoryResponse> {
        return apiRequest<InningsSummaryHistoryResponse>(
            `/matches/${encodeURIComponent(matchId)}/innings-summaries?limit=${limit}`,
            {
                method: 'GET',
                signal,
            },
        )
    },
}