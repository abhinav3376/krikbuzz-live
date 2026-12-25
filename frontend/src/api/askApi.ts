import { apiRequest } from './client'
import type { AskRequest, AskResponse } from '../types/ask'

export function askMatch(
    matchId: string,
    request: AskRequest,
    token: string,
    signal?: AbortSignal,
): Promise<AskResponse> {
    return apiRequest<AskResponse>(
        `/matches/${encodeURIComponent(matchId)}/ask`,
        {
            method: 'POST',
            token,
            signal,
            body: JSON.stringify(request),
        },
    )
}