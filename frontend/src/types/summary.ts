export type SummarySource = 'AI' | 'FALLBACK'

export interface InningsSummary {
    type: 'innings_summary'
    matchId: string
    inningsId: number
    cycleNumber: number
    inningsNumber: number
    battingTeam: string
    bowlingTeam: string
    highlights: string[]
    source: SummarySource
    model: string | null
    createdAt: string
    updatedAt: string
}

export interface InningsSummaryHistoryResponse {
    matchId: string
    summaries: InningsSummary[]
}