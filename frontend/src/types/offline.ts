import type { Ball, Match } from './match'

export interface OfflineScorecard {
    matchId: string
    match: Match
    balls: Ball[]
    savedAt: number
    schemaVersion: 1
}
