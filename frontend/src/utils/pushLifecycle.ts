import {
    subscribeToPush,
    unsubscribeFromPush,
} from '../api/pushApi'

import {
    getPushRegistration,
    isPushSupported,
    serializePushSubscription,
} from './pushSubscription'

interface PushOwnership {
    userId: number
    matchId: string
    endpoint: string
}

const STORAGE_KEY = 'krikbuzz-push-ownership'

export function getPushOwnership(): PushOwnership | null {
    try {
        const raw = localStorage.getItem(STORAGE_KEY)

        if (!raw) {
            return null
        }

        const value = JSON.parse(raw) as PushOwnership

        if (
            !Number.isSafeInteger(value.userId) ||
            typeof value.matchId !== 'string' ||
            typeof value.endpoint !== 'string'
        ) {
            return null
        }

        return value
    } catch {
        return null
    }
}

export function savePushOwnership(
    ownership: PushOwnership,
): void {
    localStorage.setItem(
        STORAGE_KEY,
        JSON.stringify(ownership),
    )
}

export function clearPushOwnership(): void {
    localStorage.removeItem(STORAGE_KEY)
}

export async function registerPushSubscription(
    matchId: string,
    userId: number,
    token: string,
    subscription: PushSubscription,
): Promise<void> {

    const ownership = getPushOwnership()

    if (
        ownership &&
        ownership.endpoint === subscription.endpoint &&
        ownership.userId !== userId
    ) {
        throw new Error(
            'This browser has alerts registered to another account. Disable those alerts before enabling new ones.',
        )
    }

    const result = await subscribeToPush(
        matchId,
        token,
        serializePushSubscription(subscription),
    )

    if (!result.subscribed) {
        throw new Error(
            'The server could not register wicket alerts.',
        )
    }

    savePushOwnership({
        userId,
        matchId,
        endpoint: subscription.endpoint,
    })
}

export async function removePushSubscription(
    matchId: string,
    userId: number,
    token: string,
): Promise<void> {

    if (!isPushSupported()) {
        return
    }

    const ownership = getPushOwnership()

    const registration = await getPushRegistration()

    const subscription =
        await registration.pushManager.getSubscription()

    if (
        ownership &&
        ownership.userId !== userId
    ) {
        throw new Error(
            'This subscription belongs to another account.',
        )
    }

    const endpoint =
        subscription?.endpoint ?? ownership?.endpoint

    if (!endpoint) {
        clearPushOwnership()
        return
    }

    let serverError: unknown = null

    try {
        await unsubscribeFromPush(
            ownership?.matchId ?? matchId,
            token,
            endpoint,
        )
    } catch (error) {
        serverError = error
    }

    if (subscription) {
        const removed = await subscription.unsubscribe()

        if (!removed) {
            throw new Error(
                'The browser could not disable wicket alerts.',
            )
        }
    }

    if (serverError === null) {
        clearPushOwnership()
    } else {
        throw new Error(
            'Browser alerts were disabled, but server cleanup could not be confirmed. Please retry when connected.',
        )
    }
}

export async function cleanupPushOnLogout(
    userId: number,
    token: string,
): Promise<void> {

    const ownership = getPushOwnership()

    if (!ownership || ownership.userId !== userId) {
        return
    }

    await removePushSubscription(
        ownership.matchId,
        userId,
        token,
    )
}
