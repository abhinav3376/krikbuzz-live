
export type MatchStatus = 'UPCOMING' | 'LIVE' | 'COMPLETED'

export type ExtraType =
    | 'NONE'
    | 'WIDE'
    | 'NO_BALL'
    | 'BYE'
    | 'LEG_BYE'

export type ConnectionStatus =
    | 'connecting'
    | 'connected'
    | 'catching-up'
    | 'reconnecting'
    | 'disconnected'

export interface Match {
    id: string
    teamA: string
    teamB: string
    status: MatchStatus
    oversPerInnings: number
    lastSeq: number
    cycleNumber: number
    innings: number
    battingTeam: string
    bowlingTeam: string
    runs: number
    wickets: number
    legalBalls: number
    overs: string
    runRate: number
    target: number | null
    striker: string | null
    nonStriker: string | null
    bowler: string | null
}

export interface Ball {
    type: 'ball'
    matchId: string
    seq: number
    cycleNumber: number
    innings: number
    over: number
    deliveryNumber: number
    batter: string
    bowler: string
    batterRuns: number
    extraRuns: number
    totalRuns: number
    extraType: ExtraType
    isLegal: boolean
    isWicket: boolean
    dismissedPlayer: string | null
    scoreAfter: number
    wicketsAfter: number
    legalBallsAfter: number
    overs: string
    runRate: number
    createdAt: string
}

export interface BallHistoryResponse {
    balls: Ball[]
}

export type PredictionBucket = '0-5' | '6-10' | '11+'

export type PredictionStatus =
    | 'PENDING'
    | 'SCORED'
    | 'CANCELLED'

export interface PredictionRequest {
    innings: number
    over: number
    bucket: PredictionBucket
    cycleNumber?: number
}

export interface Prediction {
    id: number
    matchId: string
    cycleNumber: number
    innings: number
    over: number
    bucket: PredictionBucket
    status: PredictionStatus
    points: number
    createdAt: string
    scoredAt: string | null
}

export interface LeaderboardEntry {
    rank: number
    userId: number
    name: string
    totalPoints: number
    totalPredictions: number
    correctPredictions: number
    nearPredictions: number
}

export interface LeaderboardResponse {
    matchId: string
    leaderboard: LeaderboardEntry[]
}

export interface SimulationResponse {
    matchId: string
    seq: number
    batterRuns: number
    extraRuns: number
    totalRuns: number
    extraType: ExtraType
    isLegal: boolean
    isWicket: boolean
    scoreAfter: number
    wicketsAfter: number
    legalBallsAfter: number
}
