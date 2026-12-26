import {
    useCallback,
    useEffect,
    useRef,
    useState,
} from 'react'

import { useAuth } from './useAuth'

import {
    getPushConfiguration,
} from '../api/pushApi'

import type {
    PushConfiguration,
} from '../api/pushApi'

import {
    decodeVapidKey,
    getPushRegistration,
    isPushSupported,
    matchesVapidKey,
} from '../utils/pushSubscription'

import {
    getPushOwnership,
    registerPushSubscription,
    removePushSubscription,
} from '../utils/pushLifecycle'

export function usePushNotifications(matchId: string) {

    const { user, token } = useAuth()

    const [supported] = useState(isPushSupported)

    const [configuration, setConfiguration] =
        useState<PushConfiguration | null>(null)

    const [subscribed, setSubscribed] = useState(false)

    const [loading, setLoading] = useState(true)

    const [busy, setBusy] = useState(false)

    const [error, setError] = useState<string | null>(null)

    const operation = useRef(false)

    const [permission, setPermission] =
        useState<NotificationPermission>(
            supported ? Notification.permission : 'denied',
        )

    const userId = user?.id

    useEffect(() => {

        const controller = new AbortController()

        let active = true

        async function initialize() {

            try {

                if (!supported) {
                    return
                }

                const config = await getPushConfiguration(
                    controller.signal,
                )

                if (!active) {
                    return
                }

                setConfiguration(config)

                const registration =
                    await navigator.serviceWorker.getRegistration('/')

                const subscription =
                    await registration?.pushManager.getSubscription()

                const ownership = getPushOwnership()

                if (!active) {
                    return
                }

                setPermission(Notification.permission)

                setSubscribed(
                    Boolean(
                        subscription &&
                        ownership &&
                        ownership.userId === userId &&
                        ownership.matchId === matchId &&
                        ownership.endpoint === subscription.endpoint &&
                        Notification.permission === 'granted',
                    ),
                )

            } catch {

                if (active) {
                    setError(
                        'Unable to check notification availability.',
                    )
                }

            } finally {

                if (active) {
                    setLoading(false)
                }
            }
        }

        void initialize()

        return () => {
            active = false
            controller.abort()
        }

    }, [supported, userId, matchId])

    const enable = useCallback(async () => {

        if (operation.current) {
            return
        }

        if (!userId || !token) {
            setError('Sign in to enable wicket alerts.')
            return
        }

        if (!supported || !configuration?.enabled) {
            setError('Wicket alerts are currently unavailable.')
            return
        }

        operation.current = true

        setBusy(true)
        setError(null)

        let createdSubscription: PushSubscription | null = null

        try {

            const granted =
                await Notification.requestPermission()

            setPermission(granted)

            if (granted !== 'granted') {
                throw new Error(
                    'Allow notifications in your browser settings to enable wicket alerts.',
                )
            }

            const registration =
                await getPushRegistration()

            const publicKey =
                decodeVapidKey(configuration.publicKey)

            let subscription =
                await registration.pushManager.getSubscription()

            if (
                subscription &&
                !matchesVapidKey(subscription, publicKey)
            ) {
                throw new Error(
                    'The notification server key has changed. Disable existing alerts before trying again.',
                )
            }

            if (!subscription) {

                subscription =
                    await registration.pushManager.subscribe({
                        userVisibleOnly: true,
                        applicationServerKey: publicKey,
                    })

                createdSubscription = subscription
            }

            await registerPushSubscription(
                matchId,
                userId,
                token,
                subscription,
            )

            setSubscribed(true)

        } catch (failure) {

            if (createdSubscription) {
                await createdSubscription.unsubscribe()
                    .catch(() => false)
            }

            setError(
                failure instanceof Error
                    ? failure.message
                    : 'Unable to enable wicket alerts.',
            )

        } finally {

            operation.current = false
            setBusy(false)
        }

    }, [
        userId,
        token,
        supported,
        configuration,
        matchId,
    ])

    const disable = useCallback(async () => {

        if (operation.current || !userId || !token) {
            return
        }

        operation.current = true

        setBusy(true)
        setError(null)

        try {

            await removePushSubscription(
                matchId,
                userId,
                token,
            )

            setSubscribed(false)

        } catch (failure) {

            setError(
                failure instanceof Error
                    ? failure.message
                    : 'Unable to disable wicket alerts.',
            )

        } finally {

            operation.current = false
            setBusy(false)
        }

    }, [userId, token, matchId])

    return {
        supported,
        available: configuration?.enabled === true,
        subscribed,
        permission,
        loading,
        busy,
        error,
        enable,
        disable,
    }
}
