
import {
    Activity,
    ArrowUpRight,
    CircleAlert,
    CircleDot,
    LoaderCircle,
    Radio,
    RefreshCw,
    Sparkles,
    Wifi,
    WifiOff,
} from 'lucide-react'

import { useLiveMatch } from './hooks/useLiveMatch'
import { useNetworkStatus } from './hooks/useNetworkStatus'
import { useOfflineScorecard } from './hooks/useOfflineScorecard'
import OfflineBanner from './features/offline/OfflineBanner'
import Scoreboard from './features/match/Scoreboard'
import HeaderAuth from './features/auth/HeaderAuth'
import NotificationBell from './features/notifications/NotificationBell'
import PredictionPanel from './features/predictions/PredictionPanel'
import LeaderboardPanel from './features/leaderboard/LeaderboardPanel'
import ChatPanel from './features/chat/ChatPanel'
import AskPanel from './features/ask/AskPanel'
import InningsSummaryPanel from './features/summary/InningsSummaryPanel'

import {
    getBallCategory,
    getBallDescription,
    getBallLabel,
} from './utils/ball'

import type { ConnectionStatus } from './types/match'

import './App.css'

const CONNECTION_LABELS: Record<ConnectionStatus, string> = {
    connecting: 'Connecting',
    connected: 'Connected',
    'catching-up': 'Catching up',
    reconnecting: 'Reconnecting',
    disconnected: 'Disconnected',
}

function App() {
    const {
        match,
        balls,
        lastSeq,
        connectionStatus,
        loading,
        error,
        chatMessages,
        chatLoading,
        chatError,
        commentaryMessages,
        commentaryLoading,
        commentaryError,
        inningsSummaries,
        summaryLoading,
        summaryError,
    } = useLiveMatch('demo')

    const online = useNetworkStatus()

    const connected =
        online && connectionStatus === 'connected'

    const {
        cachedScorecard,
        cacheLoading,
        lastSavedAt,
    } = useOfflineScorecard({
        matchId: 'demo',
        match,
        balls,
        connected,
    })

    const offlineMode =
        !online ||
        connectionStatus === 'disconnected' ||
        connectionStatus === 'reconnecting' ||
        connectionStatus === 'catching-up' ||
        (!connected && cachedScorecard !== null)

    const offlineMatch =
        match ?? cachedScorecard?.match ?? null

    const offlineBalls =
        match ? balls : cachedScorecard?.balls ?? []

    const recentFeed = balls.slice(-20).reverse()

    const commentaryBySequence = new Map(
        commentaryMessages.map(message => [
            message.seq,
            message,
        ]),
    )

    return (
        <div className="app-shell">
            <a className="skip-link" href="#main-content">
                Skip to main content
            </a>

            <header className="site-header">
                <div className="header-inner">
                    <a className="brand" href="/">
                        <span className="brand-icon">
                            <Activity size={25} strokeWidth={2.8} />
                        </span>

                        <div className="brand-text">
                            <span className="brand-name">
                                krikbuzz<span>live</span>
                            </span>

                            <span className="brand-tagline">
                                Every ball. Every moment.
                            </span>
                        </div>
                    </a>

                    <div className="header-actions">
                        <div
                            className={`connection-indicator connection-${!online ? 'disconnected' : connectionStatus}`}
                            role="status"
                            title={!online ? 'Offline' : CONNECTION_LABELS[connectionStatus]}
                        >
                            {connected ? (
                                <Wifi size={16} />
                            ) : !online || connectionStatus === 'disconnected' ? (
                                <WifiOff size={16} />
                            ) : (
                                <RefreshCw
                                    size={16}
                                    className="spin"
                                />
                            )}

                            <span>
                                {!online ? 'Offline' : CONNECTION_LABELS[connectionStatus]}
                            </span>
                        </div>

                        {!offlineMode && (
                            <NotificationBell matchId="demo" />
                        )}

                        {!offlineMode && <HeaderAuth />}
                    </div>
                </div>
            </header>

            <main id="main-content" className="main-container">
                <section className="page-intro">
                    <div>
                        <div className="section-eyebrow intro-eyebrow">
                            <Radio size={15} />
                            THE GAME. AS IT HAPPENS.
                        </div>

                        <h1>Match Centre</h1>

                        <p>
                            Live cricket, real-time action and every
                            delivery in one place.
                        </p>
                    </div>

                    <div className="match-type-badge">
                        <CircleDot size={16} />
                        {offlineMode ? 'Offline scorecard' : 'Always-live demo'}
                    </div>
                </section>

                {offlineMode && (
                    <>
                        <OfflineBanner
                            online={online}
                            savedAt={lastSavedAt}
                            hasScorecard={offlineMatch !== null}
                        />

                        {offlineMatch ? (
                            <Scoreboard
                                match={offlineMatch}
                                balls={offlineBalls}
                                offline
                            />
                        ) : (
                            <section className="state-panel">
                                <WifiOff size={34} />

                                <h2>
                                    {cacheLoading
                                        ? 'Loading saved scorecard'
                                        : 'No offline scorecard available'}
                                </h2>

                                <p>
                                    Connect to the internet to load
                                    and save the latest match score.
                                </p>
                            </section>
                        )}

                        <section className="content-card offline-feature-notice">
                            <h2>Live features paused</h2>

                            <p>
                                Predictions, chat, AI insights and
                                live commentary will become available
                                when the live connection returns.
                            </p>
                        </section>
                    </>
                )}

                {!offlineMode && error && (
                    <div className="error-banner" role="alert">
                        <CircleAlert size={20} />

                        <div>
                            <strong>Connection interrupted</strong>
                            <p>{error}</p>
                            <p>Automatic recovery is enabled.</p>
                        </div>
                    </div>
                )}

                {!offlineMode && loading && !match && (
                    <section
                        className="state-panel"
                        aria-label="Loading match"
                    >
                        <LoaderCircle
                            size={34}
                            className="spin accent-value"
                        />

                        <h2>Getting you to the crease</h2>

                        <p>Loading the latest match information...</p>
                    </section>
                )}

                {!offlineMode && !loading && !match && (
                    <section className="state-panel">
                        <WifiOff size={34} />

                        <h2>Waiting for the live match</h2>

                        <p>
                            We will reconnect automatically when
                            the server becomes available.
                        </p>
                    </section>
                )}

                {!offlineMode && match && (
                    <>
                        <Scoreboard match={match} balls={balls} />

                        <div className="match-content-grid">
                            <section className="content-card">
                                <div className="card-header">
                                    <div>
                                        <span className="section-eyebrow">
                                            BALL BY BALL
                                        </span>

                                        <h2>Live commentary</h2>
                                    </div>

                                    <span className="feed-status">
                                        <span
                                            className={
                                                connected
                                                    ? 'feed-dot'
                                                    : 'feed-dot feed-dot-offline'
                                            }
                                        />

                                        {connected ? 'Live' : 'Recovering'}
                                    </span>
                                </div>

                                <div className="commentary-notice">
                                    <Sparkles size={14} />
                                    AI-assisted commentary with factual fallback
                                </div>

                                {commentaryLoading && (
                                    <div
                                        className="commentary-notice"
                                        role="status"
                                    >
                                        <LoaderCircle
                                            size={14}
                                            className="spin"
                                        />

                                        Synchronizing saved commentary...
                                    </div>
                                )}

                                {commentaryError && (
                                    <div
                                        className="commentary-notice"
                                        role="status"
                                    >
                                        <CircleAlert size={14} />

                                        Saved commentary temporarily
                                        unavailable. Ball updates continue.
                                    </div>
                                )}

                                {recentFeed.length === 0 ? (
                                    <div className="empty-state">
                                        Waiting for the first delivery.
                                    </div>
                                ) : (
                                    <div className="commentary-list">
                                        {recentFeed.map(ball => {
                                            const commentary =
                                                commentaryBySequence.get(
                                                    ball.seq,
                                                )

                                            const aiAssisted =
                                                commentary?.source === 'AI'

                                            return (
                                                <article
                                                    key={ball.seq}
                                                    className="commentary-item"
                                                >
                                                    <div className="delivery-position">
                                                        <strong>
                                                            {ball.overs}
                                                        </strong>

                                                        <span>
                                                            #{ball.seq}
                                                        </span>
                                                    </div>

                                                    <span
                                                        className={`ball-chip ball-${getBallCategory(ball)}`}
                                                    >
                                                        {getBallLabel(ball)}
                                                    </span>

                                                    <div className="commentary-text">
                                                        <p>
                                                            {commentary?.commentary ??
                                                                getBallDescription(ball)}
                                                        </p>

                                                        <span>
                                                            Innings {ball.innings}
                                                            {' · '}
                                                            {ball.scoreAfter}/
                                                            {ball.wicketsAfter}
                                                            {' · '}
                                                            Match #{ball.cycleNumber}
                                                            {' · '}

                                                            {aiAssisted ? (
                                                                <strong
                                                                    className="accent-value"
                                                                    title={
                                                                        commentary.model ??
                                                                        'AI-assisted commentary'
                                                                    }
                                                                >
                                                                    AI-assisted
                                                                </strong>
                                                            ) : commentary ? (
                                                                'Factual fallback'
                                                            ) : (
                                                                'Ball data'
                                                            )}
                                                        </span>
                                                    </div>
                                                </article>
                                            )
                                        })}
                                    </div>
                                )}
                            </section>

                            <aside
                                className="match-sidebar"
                                aria-label="Innings highlights, match predictions, leaderboard, Ask Match, fan chat and stream information"
                            >
                                <InningsSummaryPanel
                                    key={`summary-${match.id}`}
                                    summaries={inningsSummaries}
                                    loading={summaryLoading}
                                    error={summaryError}
                                />

                                <PredictionPanel matchId={match.id} />

                                <LeaderboardPanel
                                    match={match}
                                    connectionStatus={connectionStatus}
                                />

                                <AskPanel
                                    key={`ask-${match.id}`}
                                    matchId={match.id}
                                />

                                <ChatPanel
                                    key={match.id}
                                    matchId={match.id}
                                    messages={chatMessages}
                                    loading={chatLoading}
                                    error={chatError}
                                    connectionStatus={connectionStatus}
                                />

                                <section className="content-card stream-card">
                                    <div className="card-header">
                                        <div>
                                            <span className="section-eyebrow">
                                                LIVE TECHNOLOGY
                                            </span>

                                            <h2>Match stream</h2>
                                        </div>

                                        <ArrowUpRight
                                            size={20}
                                            className="accent-value"
                                        />
                                    </div>

                                    <div className="stream-visual">
                                        <Radio size={38} />

                                        <span>
                                            {connected
                                                ? 'Receiving live updates'
                                                : CONNECTION_LABELS[connectionStatus]}
                                        </span>
                                    </div>

                                    <div className="stream-stat">
                                        <span>Connection</span>

                                        <strong>
                                            {!online ? 'Offline' : CONNECTION_LABELS[connectionStatus]}
                                        </strong>
                                    </div>

                                    <div className="stream-stat">
                                        <span>Last delivery sequence</span>

                                        <strong>
                                            {lastSeq.toLocaleString()}
                                        </strong>
                                    </div>

                                    <div className="stream-stat">
                                        <span>Buffered deliveries</span>

                                        <strong>{balls.length}</strong>
                                    </div>

                                    <div className="stream-stat">
                                        <span>Saved commentary</span>

                                        <strong>
                                            {commentaryMessages.length}
                                        </strong>
                                    </div>

                                    <div className="stream-stat">
                                        <span>Recovery</span>

                                        <strong className="accent-value">
                                            Automatic
                                        </strong>
                                    </div>

                                    <p className="stream-description">
                                        Missed deliveries are recovered in
                                        sequence when your connection returns.
                                    </p>
                                </section>
                            </aside>
                        </div>
                    </>
                )}
            </main>

            <footer className="site-footer">
                <span>
                    Krikbuzz Live · Cricket without interruption
                </span>

                <span>Real-time simulated cricket</span>
            </footer>
        </div>
    )
}

export default App
