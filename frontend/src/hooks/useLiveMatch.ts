
import { useEffect, useState } from 'react'
import { matchApi } from '../api/matchApi'
import { chatApi } from '../api/chatApi'
import { commentaryApi } from '../api/commentaryApi'
import { summaryApi } from '../api/summaryApi'

import {
    isInningsSummary,
    mergeInningsSummaries,
} from '../utils/summary'

import type { InningsSummary } from '../types/summary'
import { isBall } from '../utils/ball'

import {
    isChatMessage,
    mergeChatMessages,
} from '../utils/chat'

import {
    isCommentaryMessage,
    mergeCommentaryMessages,
} from '../utils/commentary'

import type {
    Ball,
    Match,
    ConnectionStatus,
} from '../types/match'

import type { ChatMessage } from '../types/chat'
import type { CommentaryMessage } from '../types/commentary'

const HISTORY_LIMIT = 200
const CHAT_HISTORY_LIMIT = 50
const COMMENTARY_HISTORY_LIMIT = 200
const INITIAL_RETRY_MS = 1000
const MAX_RETRY_MS = 15000
const CONNECTION_TIMEOUT_MS = 10000
const SNAPSHOT_REFRESH_MS = 5000
const CHAT_REFRESH_MS = 15000
const COMMENTARY_REFRESH_MS = 15000
const SUMMARY_HISTORY_LIMIT = 10
const SUMMARY_REFRESH_MS = 30000

interface LiveMatchState {
    match: Match | null
    balls: Ball[]
    chatMessages: ChatMessage[]
    chatLoading: boolean
    chatError: string | null
    commentaryMessages: CommentaryMessage[]
    commentaryLoading: boolean
    commentaryError: string | null
    inningsSummaries: InningsSummary[]
    summaryLoading: boolean
    summaryError: string | null
    lastSeq: number
    connectionStatus: ConnectionStatus
    loading: boolean
    error: string | null
}

const initialState: LiveMatchState = {
    match: null,
    balls: [],
    chatMessages: [],
    chatLoading: true,
    chatError: null,
    commentaryMessages: [],
    commentaryLoading: true,
    commentaryError: null,
    inningsSummaries: [],
    summaryLoading: true,
    summaryError: null,
    lastSeq: 0,
    connectionStatus: 'connecting',
    loading: true,
    error: null,
}

function createWebSocketUrl(
    matchId: string,
    since: number,
): string {
    const protocol =
        window.location.protocol === 'https:' ? 'wss:' : 'ws:'

    const params = new URLSearchParams({
        matchId,
        since: String(since),
    })

    return `${protocol}//${window.location.host}/ws?${params}`
}

function applyBallToMatch(match: Match, ball: Ball): Match {
    if (ball.seq <= match.lastSeq) {
        return match
    }

    const inningsChanged =
        match.cycleNumber !== ball.cycleNumber ||
        match.innings !== ball.innings

    const battingTeam =
        ball.innings === 1 ? match.teamA : match.teamB

    const bowlingTeam =
        ball.innings === 1 ? match.teamB : match.teamA

    return {
        ...match,
        lastSeq: ball.seq,
        cycleNumber: ball.cycleNumber,
        innings: ball.innings,
        battingTeam,
        bowlingTeam,
        runs: ball.scoreAfter,
        wickets: ball.wicketsAfter,
        legalBalls: ball.legalBallsAfter,
        overs: ball.overs,
        runRate: ball.runRate,
        target: inningsChanged ? null : match.target,
        striker: null,
        nonStriker: null,
        bowler: ball.bowler,
    }
}

export function useLiveMatch(
    matchId: string = 'demo',
): LiveMatchState {
    const [state, setState] =
        useState<LiveMatchState>(initialState)

    useEffect(() => {
        let disposed = false
        let initialized = false
        let lastSeq = 0
        let retryDelay = INITIAL_RETRY_MS
        let replayTarget = 0

        let socket: WebSocket | null = null
        let reconnectTimer: number | undefined
        let connectionTimer: number | undefined
        let refreshTimer: number | undefined

        let refreshing = false
        let refreshingChat = false
        let chatRefreshPending = false
        let refreshingCommentary = false
        let commentaryRefreshPending = false
        let refreshingSummary = false
        let summaryRefreshPending = false

        const controller = new AbortController()

        setState(initialState)

        function updateState(
            update: (previous: LiveMatchState) => LiveMatchState,
        ) {
            if (!disposed) {
                setState(update)
            }
        }

        function clearConnectionTimer() {
            if (connectionTimer !== undefined) {
                window.clearTimeout(connectionTimer)
                connectionTimer = undefined
            }
        }

        async function refreshChatHistory() {
            if (disposed) {
                return
            }

            if (refreshingChat) {
                chatRefreshPending = true
                return
            }

            refreshingChat = true

            try {
                const history = await chatApi.getHistory(
                    matchId,
                    controller.signal,
                )

                if (disposed) {
                    return
                }

                if (
                    history.matchId !== matchId ||
                    !Array.isArray(history.messages) ||
                    !history.messages.every(
                        message =>
                            isChatMessage(message) &&
                            message.matchId === matchId,
                    )
                ) {
                    throw new Error('Invalid chat history.')
                }

                updateState(previous => ({
                    ...previous,
                    chatMessages: mergeChatMessages(
                        previous.chatMessages,
                        history.messages,
                        CHAT_HISTORY_LIMIT,
                    ),
                    chatLoading: false,
                    chatError: null,
                }))
            } catch {
                if (!disposed) {
                    updateState(previous => ({
                        ...previous,
                        chatLoading: false,
                        chatError: 'Unable to refresh chat history.',
                    }))
                }
            } finally {
                refreshingChat = false

                if (chatRefreshPending && !disposed) {
                    chatRefreshPending = false
                    void refreshChatHistory()
                }
            }
        }

        async function refreshCommentaryHistory() {
            if (disposed) {
                return
            }

            if (refreshingCommentary) {
                commentaryRefreshPending = true
                return
            }

            refreshingCommentary = true

            try {
                const history = await commentaryApi.getHistory(
                    matchId,
                    controller.signal,
                    COMMENTARY_HISTORY_LIMIT,
                )

                if (disposed) {
                    return
                }

                if (
                    history.matchId !== matchId ||
                    !Array.isArray(history.commentary) ||
                    !history.commentary.every(
                        message =>
                            isCommentaryMessage(message) &&
                            message.matchId === matchId,
                    )
                ) {
                    throw new Error('Invalid commentary history.')
                }

                updateState(previous => ({
                    ...previous,
                    commentaryMessages: mergeCommentaryMessages(
                        previous.commentaryMessages,
                        history.commentary,
                        COMMENTARY_HISTORY_LIMIT,
                    ),
                    commentaryLoading: false,
                    commentaryError: null,
                }))
            } catch {
                if (!disposed) {
                    updateState(previous => ({
                        ...previous,
                        commentaryLoading: false,
                        commentaryError:
                            'Unable to refresh saved commentary.',
                    }))
                }
            } finally {
                refreshingCommentary = false

                if (
                    commentaryRefreshPending &&
                    !disposed
                ) {
                    commentaryRefreshPending = false
                    void refreshCommentaryHistory()
                }
            }
        }

        async function refreshSummaryHistory() {
            if (disposed) {
                return
            }

            if (refreshingSummary) {
                summaryRefreshPending = true
                return
            }

            refreshingSummary = true

            try {
                const history = await summaryApi.getHistory(
                    matchId,
                    controller.signal,
                    SUMMARY_HISTORY_LIMIT,
                )

                if (disposed) {
                    return
                }

                if (
                    history.matchId !== matchId ||
                    !Array.isArray(history.summaries) ||
                    !history.summaries.every(
                        summary =>
                            isInningsSummary(summary) &&
                            summary.matchId === matchId,
                    )
                ) {
                    throw new Error('Invalid innings summary history.')
                }

                updateState(previous => ({
                    ...previous,
                    inningsSummaries: mergeInningsSummaries(
                        previous.inningsSummaries,
                        history.summaries,
                        SUMMARY_HISTORY_LIMIT,
                    ),
                    summaryLoading: false,
                    summaryError: null,
                }))
            } catch {
                if (!disposed) {
                    updateState(previous => ({
                        ...previous,
                        summaryLoading: false,
                        summaryError:
                            'Unable to refresh innings summaries.',
                    }))
                }
            } finally {
                refreshingSummary = false

                if (summaryRefreshPending && !disposed) {
                    summaryRefreshPending = false
                    void refreshSummaryHistory()
                }
            }
        }

        function scheduleReconnect() {
            if (disposed || reconnectTimer !== undefined) {
                return
            }

            updateState(previous => ({
                ...previous,
                connectionStatus: 'reconnecting',
            }))

            const delay = retryDelay

            retryDelay = Math.min(
                retryDelay * 2,
                MAX_RETRY_MS,
            )

            reconnectTimer = window.setTimeout(() => {
                reconnectTimer = undefined

                if (initialized) {
                    void reconnect()
                } else {
                    void initialize()
                }
            }, delay)
        }

        async function fetchMatch(): Promise<Match> {
            const matches = await matchApi.getMatches(
                controller.signal,
            )

            const match = matches.find(
                item => item.id === matchId,
            )

            if (!match) {
                throw new Error('Match not found.')
            }

            return match
        }

        async function refreshSnapshot() {
            if (disposed || refreshing || !initialized) {
                return
            }

            refreshing = true

            try {
                const snapshot = await fetchMatch()

                if (disposed) {
                    return
                }

                updateState(previous => {
                    if (
                        !previous.match ||
                        snapshot.lastSeq !== previous.lastSeq
                    ) {
                        return previous
                    }

                    return {
                        ...previous,
                        match: snapshot,
                    }
                })
            } catch {
                return
            } finally {
                refreshing = false
            }
        }

        function connect() {
            if (disposed) {
                return
            }

            clearConnectionTimer()

            updateState(previous => ({
                ...previous,
                connectionStatus: 'connecting',
            }))

            let currentSocket: WebSocket

            try {
                currentSocket = new WebSocket(
                    createWebSocketUrl(matchId, lastSeq),
                )
            } catch {
                scheduleReconnect()
                return
            }

            socket = currentSocket

            connectionTimer = window.setTimeout(() => {
                if (
                    !disposed &&
                    socket === currentSocket &&
                    currentSocket.readyState === WebSocket.CONNECTING
                ) {
                    currentSocket.close()
                }
            }, CONNECTION_TIMEOUT_MS)

            currentSocket.onopen = () => {
                if (disposed || socket !== currentSocket) {
                    return
                }

                clearConnectionTimer()

                updateState(previous => ({
                    ...previous,
                    loading: false,
                    error: null,
                    connectionStatus:
                        lastSeq < replayTarget
                            ? 'catching-up'
                            : 'connected',
                }))

                void refreshChatHistory()
                void refreshCommentaryHistory()
                void refreshSummaryHistory()
            }

            currentSocket.onmessage = event => {
                if (disposed || socket !== currentSocket) {
                    return
                }

                let message: unknown

                try {
                    message = JSON.parse(event.data)
                } catch {
                    currentSocket.close(4000, 'Invalid JSON')
                    return
                }

                if (isChatMessage(message)) {
                    if (message.matchId !== matchId) {
                        return
                    }

                    updateState(previous => ({
                        ...previous,
                        chatMessages: mergeChatMessages(
                            previous.chatMessages,
                            [message],
                            CHAT_HISTORY_LIMIT,
                        ),
                        chatLoading: false,
                    }))

                    return
                }

                if (isCommentaryMessage(message)) {
                    if (message.matchId !== matchId) {
                        return
                    }

                    updateState(previous => ({
                        ...previous,
                        commentaryMessages: mergeCommentaryMessages(
                            previous.commentaryMessages,
                            [message],
                            COMMENTARY_HISTORY_LIMIT,
                        ),
                        commentaryLoading: false,
                    }))

                    return
                }

                if (
                    message !== null &&
                    typeof message === 'object' &&
                    'type' in message &&
                    message.type === 'commentary'
                ) {
                    void refreshCommentaryHistory()
                    return
                }

                if (isInningsSummary(message)) {
                    if (message.matchId !== matchId) {
                        return
                    }

                    updateState(previous => ({
                        ...previous,
                        inningsSummaries: mergeInningsSummaries(
                            previous.inningsSummaries,
                            [message],
                            SUMMARY_HISTORY_LIMIT,
                        ),
                        summaryLoading: false,
                    }))

                    return
                }

                if (
                    message !== null &&
                    typeof message === 'object' &&
                    'type' in message &&
                    message.type === 'innings_summary'
                ) {
                    void refreshSummaryHistory()
                    return
                }

                if (!isBall(message) || message.matchId !== matchId) {
                    currentSocket.close(4000, 'Invalid ball event')
                    return
                }

                if (message.seq <= lastSeq) {
                    return
                }

                if (message.seq !== lastSeq + 1) {
                    updateState(previous => ({
                        ...previous,
                        connectionStatus: 'catching-up',
                        error: 'Missing deliveries detected. Recovering...',
                    }))

                    currentSocket.close(4001, 'Sequence gap')
                    return
                }

                lastSeq = message.seq
                retryDelay = INITIAL_RETRY_MS

                const connectionStatus: ConnectionStatus =
                    lastSeq < replayTarget
                        ? 'catching-up'
                        : 'connected'

                updateState(previous => ({
                    ...previous,
                    match: previous.match
                        ? applyBallToMatch(previous.match, message)
                        : null,
                    balls: [
                        ...previous.balls,
                        message,
                    ].slice(-HISTORY_LIMIT),
                    lastSeq: message.seq,
                    connectionStatus,
                    loading: false,
                    error: null,
                }))

                void refreshSnapshot()
            }

            currentSocket.onerror = () => {
                if (disposed || socket !== currentSocket) {
                    return
                }

                currentSocket.close()
            }

            currentSocket.onclose = () => {
                if (disposed || socket !== currentSocket) {
                    return
                }

                clearConnectionTimer()
                socket = null
                scheduleReconnect()
            }
        }

        async function reconnect() {
            if (disposed) {
                return
            }

            try {
                const snapshot = await fetchMatch()

                if (disposed) {
                    return
                }

                replayTarget = snapshot.lastSeq

                if (replayTarget < lastSeq) {
                    initialized = false
                    lastSeq = 0

                    updateState(previous => ({
                        ...previous,
                        commentaryMessages: [],
                        inningsSummaries: [],
                    }))

                    await initialize()
                    return
                }

                connect()
            } catch {
                scheduleReconnect()
            }
        }

        async function initialize() {
            if (disposed) {
                return
            }

            try {
                const snapshot = await fetchMatch()

                const since = Math.max(
                    0,
                    snapshot.lastSeq - HISTORY_LIMIT,
                )

                const history = await matchApi.getBalls(
                    matchId,
                    since,
                    controller.signal,
                )

                if (disposed) {
                    return
                }

                if (!Array.isArray(history.balls)) {
                    throw new Error('Invalid ball history.')
                }

                let expectedSequence = since + 1
                let currentMatch = snapshot

                for (const ball of history.balls) {
                    if (
                        !isBall(ball) ||
                        ball.matchId !== matchId ||
                        ball.seq !== expectedSequence
                    ) {
                        throw new Error('Invalid ball history sequence.')
                    }

                    currentMatch = applyBallToMatch(
                        currentMatch,
                        ball,
                    )

                    expectedSequence++
                }

                const historyLastSeq = expectedSequence - 1

                if (historyLastSeq < snapshot.lastSeq) {
                    throw new Error('Incomplete ball history.')
                }

                lastSeq = historyLastSeq
                replayTarget = lastSeq
                initialized = true

                updateState(previous => ({
                    ...previous,
                    match: currentMatch,
                    balls: history.balls.slice(-HISTORY_LIMIT),
                    lastSeq,
                    connectionStatus: 'connecting',
                    loading: false,
                    error: null,
                }))

                if (refreshTimer === undefined) {
                    refreshTimer = window.setInterval(
                        () => void refreshSnapshot(),
                        SNAPSHOT_REFRESH_MS,
                    )
                }

                connect()
            } catch (error) {
                if (disposed) {
                    return
                }

                updateState(previous => ({
                    ...previous,
                    loading: false,
                    connectionStatus: 'disconnected',
                    error:
                        error instanceof Error
                            ? error.message
                            : 'Unable to load the live match.',
                }))

                scheduleReconnect()
            }
        }

        void refreshChatHistory()
        void refreshCommentaryHistory()
        void refreshSummaryHistory()

        const chatRefreshTimer = window.setInterval(
            () => void refreshChatHistory(),
            CHAT_REFRESH_MS,
        )

        const commentaryRefreshTimer = window.setInterval(
            () => void refreshCommentaryHistory(),
            COMMENTARY_REFRESH_MS,
        )

        const summaryRefreshTimer = window.setInterval(
            () => void refreshSummaryHistory(),
            SUMMARY_REFRESH_MS,
        )

        void initialize()

        return () => {
            disposed = true
            controller.abort()

            clearConnectionTimer()

            if (reconnectTimer !== undefined) {
                window.clearTimeout(reconnectTimer)
            }

            if (refreshTimer !== undefined) {
                window.clearInterval(refreshTimer)
            }

            window.clearInterval(chatRefreshTimer)
            window.clearInterval(commentaryRefreshTimer)
            window.clearInterval(summaryRefreshTimer)

            if (socket) {
                socket.onopen = null
                socket.onmessage = null
                socket.onerror = null
                socket.onclose = null
                socket.close()
                socket = null
            }
        }
    }, [matchId])

    return state
}
