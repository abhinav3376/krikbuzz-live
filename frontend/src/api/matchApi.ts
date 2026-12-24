
import { apiRequest } from './client'

import type {
    Match,
    BallHistoryResponse,
    PredictionRequest,
    Prediction,
    LeaderboardResponse,
    SimulationResponse,
} from '../types/match'

function matchPath(matchId: string): string {
    return `/matches/${encodeURIComponent(matchId)}`
}

export const matchApi = {
    getMatches(signal?: AbortSignal): Promise<Match[]> {
        return apiRequest<Match[]>('/matches', {
            signal,
        })
    },

    getBalls(
        matchId: string,
        since: number,
        signal?: AbortSignal,
    ): Promise<BallHistoryResponse> {
        return apiRequest<BallHistoryResponse>(
            `${matchPath(matchId)}/balls?since=${since}`,
            { signal },
        )
    },

    submitPrediction(
        matchId: string,
        prediction: PredictionRequest,
        token: string,
    ): Promise<Prediction> {
        return apiRequest<Prediction>(
            `${matchPath(matchId)}/predictions`,
            {
                method: 'POST',
                token,
                body: JSON.stringify(prediction),
            },
        )
    },

    getLeaderboard(
        matchId: string,
        signal?: AbortSignal,
    ): Promise<LeaderboardResponse> {
        return apiRequest<LeaderboardResponse>(
            `${matchPath(matchId)}/leaderboard`,
            { signal },
        )
    },

    simulateBall(
        matchId: string,
        token: string,
    ): Promise<SimulationResponse> {
        return apiRequest<SimulationResponse>(
            `${matchPath(matchId)}/simulate`,
            {
                method: 'POST',
                token,
            },
        )
    },
}
