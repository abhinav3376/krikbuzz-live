import { useEffect, useRef, useState } from 'react'

import {
    loadScorecard,
    saveScorecard,
    clearScorecard,
} from '../storage/scorecardStorage'

import type { Ball, Match } from '../types/match'
import type { OfflineScorecard } from '../types/offline'

interface OfflineScorecardOptions {
    matchId: string
    match: Match | null
    balls: Ball[]
    connected: boolean
}

export function useOfflineScorecard({
    matchId,
    match,
    balls,
    connected,
}: OfflineScorecardOptions) {
    const [cachedScorecard, setCachedScorecard] =
        useState<OfflineScorecard | null>(null)

    const [cacheLoading, setCacheLoading] = useState(true)

    const [lastSavedAt, setLastSavedAt] =
        useState<number | null>(null)

    const lastSequence = useRef<number | null>(null)

    const writeQueue = useRef<Promise<void>>(
        Promise.resolve(),
    )

    useEffect(() => {
        let disposed = false

        lastSequence.current = null

        loadScorecard(matchId)
            .then(snapshot => {
                if (disposed) {
                    return
                }

                setCachedScorecard(snapshot)

                if (snapshot) {
                    lastSequence.current =
                        snapshot.match.lastSeq

                    setLastSavedAt(snapshot.savedAt)
                }
            })
            .catch(() => {
                if (!disposed) {
                    setCachedScorecard(null)
                }
            })
            .finally(() => {
                if (!disposed) {
                    setCacheLoading(false)
                }
            })

        return () => {
            disposed = true
        }
    }, [matchId])

    useEffect(() => {
        if (
            cacheLoading ||
            !connected ||
            !match ||
            match.id !== matchId
        ) {
            return
        }

        let disposed = false

        const currentMatch = match
        const currentBalls = balls

        writeQueue.current = writeQueue.current
            .catch(() => undefined)
            .then(async () => {
                if (disposed) {
                    return
                }

                if (
                    lastSequence.current !== null &&
                    currentMatch.lastSeq < lastSequence.current
                ) {
                    await clearScorecard(matchId)
                }

                await saveScorecard(
                    currentMatch,
                    currentBalls,
                )

                lastSequence.current = currentMatch.lastSeq

                const snapshot = await loadScorecard(matchId)

                if (!disposed && snapshot) {
                    setCachedScorecard(snapshot)
                    setLastSavedAt(snapshot.savedAt)
                }
            })
            .catch(error => {
                console.warn(
                    'Unable to persist offline scorecard:',
                    error,
                )
            })

        return () => {
            disposed = true
        }
    }, [
        matchId,
        match,
        balls,
        connected,
        cacheLoading,
    ])

    return {
        cachedScorecard,
        cacheLoading,
        lastSavedAt,
    }
}
