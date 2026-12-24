
import { useCallback, useEffect, useState } from 'react'

import { leaderboardApi } from '../api/leaderboardApi'

import type {
    LeaderboardEntry,
} from '../types/prediction'

import type {
    ConnectionStatus,
    Match,
} from '../types/match'

interface LeaderboardState {
    matchId: string
    entries: LeaderboardEntry[]
    loading: boolean
    error: string | null
    updatedAt: number | null
}

const REFRESH_INTERVAL = 15000

export function useLeaderboard(
    match: Match,
    connectionStatus: ConnectionStatus,
) {
    const matchId = match.id

    const [state, setState] =
        useState<LeaderboardState>({
            matchId,
            entries: [],
            loading: true,
            error: null,
            updatedAt: null,
        })

    const [refreshVersion, setRefreshVersion] =
        useState(0)

    const completedOvers =
        Math.floor(match.legalBalls / 6)

    const settlementKey = [
        match.cycleNumber,
        match.innings,
        completedOvers,
        match.status,
    ].join(':')

    const connected =
        connectionStatus === 'connected'

    useEffect(() => {
        const controller = new AbortController()

        let refreshing = false

        async function loadLeaderboard() {
            if (
                refreshing ||
                controller.signal.aborted
            ) {
                return
            }

            refreshing = true

            try {
                const response =
                    await leaderboardApi.getLeaderboard(
                        matchId,
                        controller.signal,
                    )

                if (controller.signal.aborted) {
                    return
                }

                if (
                    response.matchId !== matchId ||
                    !Array.isArray(response.leaderboard)
                ) {
                    throw new Error(
                        'Invalid leaderboard response.',
                    )
                }

                setState({
                    matchId,
                    entries: response.leaderboard,
                    loading: false,
                    error: null,
                    updatedAt: Date.now(),
                })
            } catch (error) {
                if (controller.signal.aborted) {
                    return
                }

                const message =
                    error instanceof Error
                        ? error.message
                        : 'Unable to load leaderboard.'

                setState(previous => ({
                    matchId,
                    entries:
                        previous.matchId === matchId
                            ? previous.entries
                            : [],
                    loading: false,
                    error: message,
                    updatedAt:
                        previous.matchId === matchId
                            ? previous.updatedAt
                            : null,
                }))
            } finally {
                refreshing = false
            }
        }

        void loadLeaderboard()

        const interval = globalThis.setInterval(() => {
            if (document.visibilityState === 'visible') {
                void loadLeaderboard()
            }
        }, REFRESH_INTERVAL)

        function handleVisibilityChange() {
            if (document.visibilityState === 'visible') {
                void loadLeaderboard()
            }
        }

        document.addEventListener(
            'visibilitychange',
            handleVisibilityChange,
        )

        return () => {
            controller.abort()

            globalThis.clearInterval(interval)

            document.removeEventListener(
                'visibilitychange',
                handleVisibilityChange,
            )
        }
    }, [
        matchId,
        settlementKey,
        connected,
        refreshVersion,
    ])

    const refresh = useCallback(() => {
        setRefreshVersion(previous => previous + 1)
    }, [])

    const ownsState = state.matchId === matchId

    return {
        entries: ownsState ? state.entries : [],
        loading: !ownsState || state.loading,
        error: ownsState ? state.error : null,
        updatedAt: ownsState ? state.updatedAt : null,
        refresh,
    }
}
