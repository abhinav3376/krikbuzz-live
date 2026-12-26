import type { PushSubscriptionPayload } from '../api/pushApi'

export function isPushSupported(): boolean {
    return (
        window.isSecureContext &&
        'serviceWorker' in navigator &&
        'PushManager' in window &&
        'Notification' in window
    )
}

export function decodeVapidKey(
    publicKey: string,
): Uint8Array<ArrayBuffer> {
    const padding = '='.repeat(
        (4 - (publicKey.length % 4)) % 4,
    )

    const base64 = (publicKey + padding)
        .replace(/-/g, '+')
        .replace(/_/g, '/')

    const decoded = window.atob(base64)

    const bytes = new Uint8Array(decoded.length)

    for (let i = 0; i < decoded.length; i++) {
        bytes[i] = decoded.charCodeAt(i)
    }

    if (bytes.length !== 65 || bytes[0] !== 4) {
        throw new Error('Invalid notification server key.')
    }

    return bytes
}

export async function getPushRegistration():
    Promise<ServiceWorkerRegistration> {

    if (!isPushSupported()) {
        throw new Error(
            'Push notifications are not supported in this browser.',
        )
    }

    const registration =
        await navigator.serviceWorker.getRegistration('/')

    if (!registration?.active) {
        throw new Error(
            'Notifications require the installed production service worker.',
        )
    }

    return registration
}

export function serializePushSubscription(
    subscription: PushSubscription,
): PushSubscriptionPayload {

    const data = subscription.toJSON()

    const p256dh = data.keys?.p256dh
    const auth = data.keys?.auth

    if (!subscription.endpoint || !p256dh || !auth) {
        throw new Error(
            'The browser returned an invalid push subscription.',
        )
    }

    return {
        endpoint: subscription.endpoint,
        keys: {
            p256dh,
            auth,
        },
    }
}

export function matchesVapidKey(
    subscription: PushSubscription,
    publicKey: Uint8Array<ArrayBuffer>,
): boolean {

    const existingKey =
        subscription.options.applicationServerKey

    if (!existingKey) {
        return false
    }

    const existing = new Uint8Array(existingKey)

    return (
        existing.length === publicKey.length &&
        existing.every(
            (value, index) => value === publicKey[index],
        )
    )
}
