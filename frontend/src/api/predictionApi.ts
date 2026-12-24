import { apiRequest } from './client'

import type {
    PredictionRequest,
    PredictionResponse,
    PredictionWindowResponse,
    PredictionHistoryResponse,
} from '../types/prediction'

const matchPath = (matchId: string) =>
    `/matches/${encodeURIComponent(matchId)}`

export const predictionApi = {
    getPredictionWindow(
        matchId: string,
        signal?: AbortSignal,
    ) {
        return apiRequest<PredictionWindowResponse>(
            `${matchPath(matchId)}/prediction-window`,
            {
                signal,
                cache: 'no-store',
            },
        )
    },

    getPredictionHistory(
        matchId: string,
        token: string,
        signal?: AbortSignal,
    ) {
        return apiRequest<PredictionHistoryResponse>(
            `${matchPath(matchId)}/predictions/me`,
            {
                token,
                signal,
                cache: 'no-store',
            },
        )
    },

    submitPrediction(
        matchId: string,
        request: PredictionRequest,
        token: string,
    ) {
        return apiRequest<PredictionResponse>(
            `${matchPath(matchId)}/predictions`,
            {
                method: 'POST',
                token,
                body: JSON.stringify(request),
            },
        )
    },
}