export type {
    PredictionBucket,
    PredictionStatus,
    PredictionRequest,
    Prediction,
    Prediction as PredictionResponse,
    LeaderboardEntry,
    LeaderboardResponse,
} from './match'

import type { Prediction } from './match'

export interface PredictionWindowResponse {
    matchId: string
    lastSeq: number
    cycleNumber: number
    innings: number
    over: number | null
    open: boolean
}

export interface PredictionHistoryResponse {
    matchId: string
    predictions: Prediction[]
}