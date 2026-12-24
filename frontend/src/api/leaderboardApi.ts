
import { apiRequest } from './client'

import type {
    LeaderboardResponse,
} from '../types/prediction'

export const leaderboardApi = {
    getLeaderboard(
        matchId: string,
        signal?: AbortSignal,
    ): Promise<LeaderboardResponse> {
        return apiRequest<LeaderboardResponse>(
            `/matches/${encodeURIComponent(matchId)}/leaderboard`,
            {
                method: 'GET',
                signal,
                cache: 'no-store',
            },
        )
    },
}
