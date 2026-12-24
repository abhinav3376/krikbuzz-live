
export interface ChatMessage {
    type: 'chat'
    id: number
    matchId: string
    userId: number
    name: string
    text: string
    createdAt: string
}

export interface ChatHistoryResponse {
    matchId: string
    messages: ChatMessage[]
}

export interface ChatRequest {
    text: string
}
