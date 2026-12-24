
import { useCallback, useEffect, useRef, useState } from 'react'
import { predictionApi } from '../api/predictionApi'
import { ApiError } from '../api/client'
import { useAuth } from './useAuth'

import type {
    Prediction,
    PredictionBucket,
    PredictionWindowResponse,
} from '../types/prediction'

interface PredictionState {
    window: PredictionWindowResponse | null
    predictions: Prediction[]
    loading: boolean
    error: string | null
}

interface PredictionSession {
    controller: AbortController
    requestVersion: number
    submitting: boolean
}

const INITIAL_STATE: PredictionState = {
    window: null,
    predictions: [],
    loading: true,
    error: null,
}

const REFRESH_INTERVAL = 3000

function getErrorMessage(error: unknown): string {
    return error instanceof Error
        ? error.message
        : 'Unable to load predictions. Please try again.'
}

export function usePredictions(matchId: string) {
    const { token, isAuthenticated } = useAuth()

    const [state, setState] =
        useState<PredictionState>(INITIAL_STATE)

    const [submitting, setSubmitting] = useState(false)

    const [submissionError, setSubmissionError] =
        useState<string | null>(null)

    const [submissionSuccess, setSubmissionSuccess] =
        useState<string | null>(null)

    const [stateOwner, setStateOwner] = useState<{
        matchId: string
        token: string | null
    } | null>(null)

    const sessionRef = useRef<PredictionSession | null>(null)

    const refresh = useCallback(async () => {
        const session = sessionRef.current

        if (!session || session.controller.signal.aborted) {
            return
        }

        const version = ++session.requestVersion
        const signal = session.controller.signal

        try {
            const [window, history] = await Promise.all([
                predictionApi.getPredictionWindow(
                    matchId,
                    signal,
                ),

                token
                    ? predictionApi.getPredictionHistory(
                        matchId,
                        token,
                        signal,
                    )
                    : Promise.resolve(null),
            ])

            if (
                signal.aborted ||
                version !== session.requestVersion
            ) {
                return
            }

            setState({
                window,
                predictions: history?.predictions ?? [],
                loading: false,
                error: null,
            })

            setStateOwner({ matchId, token })
        } catch (error) {
            if (
                signal.aborted ||
                version !== session.requestVersion
            ) {
                return
            }

            setState(previous => ({
                ...previous,
                loading: false,
                error: getErrorMessage(error),
            }))

            setStateOwner({ matchId, token })
        }
    }, [matchId, token])

    useEffect(() => {
        const session: PredictionSession = {
            controller: new AbortController(),
            requestVersion: 0,
            submitting: false,
        }

        sessionRef.current = session

        let refreshing = false

        async function update() {
            if (
                refreshing ||
                session.submitting ||
                session.controller.signal.aborted
            ) {
                return
            }

            refreshing = true

            try {
                await refresh()
            } finally {
                refreshing = false
            }
        }

        void update()

        const interval = globalThis.setInterval(() => {
            if (document.visibilityState === 'visible') {
                void update()
            }
        }, REFRESH_INTERVAL)

        function handleVisibilityChange() {
            if (document.visibilityState === 'visible') {
                void update()
            }
        }

        document.addEventListener(
            'visibilitychange',
            handleVisibilityChange,
        )

        return () => {
            session.controller.abort()

            globalThis.clearInterval(interval)

            document.removeEventListener(
                'visibilitychange',
                handleVisibilityChange,
            )
        }
    }, [refresh])

    const ownsState =
        stateOwner?.matchId === matchId &&
        stateOwner?.token === token

    const window = ownsState ? state.window : null

    const predictions =
        ownsState && isAuthenticated
            ? state.predictions
            : []

    const currentPrediction =
        window?.open
            ? predictions.find(
            prediction =>
                prediction.matchId === matchId &&
                prediction.cycleNumber === window.cycleNumber &&
                prediction.innings === window.innings &&
                prediction.over === window.over,
        ) ?? null
            : null

    const submitPrediction = useCallback(
        async (bucket: PredictionBucket): Promise<boolean> => {
            const session = sessionRef.current

            if (
                !session ||
                session.submitting ||
                session.controller.signal.aborted
            ) {
                return false
            }

            setSubmissionError(null)
            setSubmissionSuccess(null)

            if (!token) {
                setSubmissionError(
                    'Sign in to submit your prediction.',
                )
                return false
            }

            if (!window?.open || window.over === null) {
                setSubmissionError(
                    'The prediction window is currently closed.',
                )
                return false
            }

            if (!ownsState || state.error) {
                setSubmissionError(
                    'Prediction data is unavailable. Please refresh.',
                )
                return false
            }

            if (currentPrediction) {
                setSubmissionError(
                    'You have already predicted this over.',
                )
                return false
            }

            session.submitting = true
            session.requestVersion++

            setSubmitting(true)

            try {
                const prediction =
                    await predictionApi.submitPrediction(
                        matchId,
                        {
                            cycleNumber: window.cycleNumber,
                            innings: window.innings,
                            over: window.over,
                            bucket,
                        },
                        token,
                    )

                if (session.controller.signal.aborted) {
                    return false
                }

                setState(previous => ({
                    ...previous,
                    predictions: [
                        prediction,
                        ...previous.predictions.filter(
                            item => item.id !== prediction.id,
                        ),
                    ],
                }))

                setSubmissionSuccess(
                    `Prediction locked for over ${prediction.over}.`,
                )

                await refresh()

                return true
            } catch (error) {
                if (session.controller.signal.aborted) {
                    return false
                }

                if (
                    error instanceof ApiError &&
                    error.status === 409
                ) {
                    setSubmissionError(
                        'This prediction is no longer available or has already been submitted.',
                    )
                } else {
                    setSubmissionError(getErrorMessage(error))
                }

                await refresh()

                return false
            } finally {
                session.submitting = false

                if (!session.controller.signal.aborted) {
                    setSubmitting(false)
                }
            }
        },
        [
            token,
            window,
            ownsState,
            state.error,
            currentPrediction,
            matchId,
            refresh,
        ],
    )

    const clearSubmissionFeedback = useCallback(() => {
        setSubmissionError(null)
        setSubmissionSuccess(null)
    }, [])

    return {
        window,
        predictions,
        currentPrediction,
        loading: !ownsState || state.loading,
        error: ownsState ? state.error : null,
        submitting: ownsState && submitting,
        submissionError: ownsState ? submissionError : null,
        submissionSuccess: ownsState ? submissionSuccess : null,
        submitPrediction,
        clearSubmissionFeedback,
        refresh,
    }
}
