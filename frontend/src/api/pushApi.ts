import { apiRequest } from './client'

export interface PushConfiguration {
    enabled: boolean
    publicKey: string
}

export interface PushSubscriptionResult {
    subscribed: boolean
}

export interface PushSubscriptionPayload {
    endpoint: string
    keys: {
        p256dh: string
        auth: string
    }
}

export function getPushConfiguration(
    signal?: AbortSignal,
): Promise<PushConfiguration> {
    return apiRequest<PushConfiguration>('/push/config', {
        signal,
        cache: 'no-store',
    })
}

export function subscribeToPush(
    matchId: string,
    token: string,
    subscription: PushSubscriptionPayload,
): Promise<PushSubscriptionResult> {
    return apiRequest<PushSubscriptionResult>(
        `/matches/${encodeURIComponent(matchId)}/push/subscribe`,
        {
            method: 'POST',
            token,
            body: JSON.stringify(subscription),
            signal: AbortSignal.timeout(15000),
        },
    )
}

export function unsubscribeFromPush(
    matchId: string,
    token: string,
    endpoint: string,
): Promise<PushSubscriptionResult> {
    return apiRequest<PushSubscriptionResult>(
        `/matches/${encodeURIComponent(matchId)}/push/unsubscribe`,
        {
            method: 'POST',
            token,
            body: JSON.stringify({ endpoint }),
            signal: AbortSignal.timeout(15000),
        },
    )
}
