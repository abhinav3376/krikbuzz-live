
export type CommentarySource = 'AI' | 'FALLBACK'

export interface CommentaryMessage {
    type: 'commentary'
    matchId: string
    seq: number
    commentary: string
    source: CommentarySource
    model: string | null
    createdAt: string
    updatedAt: string
}

export interface CommentaryHistoryResponse {
    matchId: string
    commentary: CommentaryMessage[]
}
