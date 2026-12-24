
import { useState } from 'react'

import {
    Trophy,
    Crown,
    Medal,
    RefreshCw,
    LoaderCircle,
    CircleAlert,
    Users,
    ChevronDown,
    ChevronUp,
    Target,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'
import { useLeaderboard } from '../../hooks/useLeaderboard'

import type {
    Match,
    ConnectionStatus,
    LeaderboardEntry,
} from '../../types/match'

import './LeaderboardPanel.css'

interface LeaderboardPanelProps {
    match: Match
    connectionStatus: ConnectionStatus
}

function getInitials(name: string): string {
    return name
        .trim()
        .split(/\s+/)
        .filter(Boolean)
        .slice(0, 2)
        .map(word => word.charAt(0).toUpperCase())
        .join('') || 'U'
}

function getRankClass(rank: number): string {
    if (rank === 1) {
        return 'leaderboard-gold'
    }

    if (rank === 2) {
        return 'leaderboard-silver'
    }

    if (rank === 3) {
        return 'leaderboard-bronze'
    }

    return 'leaderboard-standard'
}

function formatNumber(value: number): string {
    return value.toLocaleString()
}

function PodiumCard({
                        entry,
                        isCurrentUser,
                    }: {
    entry: LeaderboardEntry
    isCurrentUser: boolean
}) {
    const RankIcon =
        entry.rank === 1 ? Crown : Medal

    return (
        <div
            className={`leaderboard-podium-card ${getRankClass(entry.rank)}`}
        >
            <RankIcon
                className="leaderboard-podium-icon"
                size={23}
                aria-hidden="true"
            />

            <div
                className="leaderboard-podium-avatar"
                aria-hidden="true"
            >
                {getInitials(entry.name)}
            </div>

            <strong
                className="leaderboard-podium-name"
                title={entry.name}
            >
                {entry.name}
            </strong>

            {isCurrentUser && (
                <span className="leaderboard-you">
          You
        </span>
            )}

            <span className="leaderboard-podium-points">
        {formatNumber(entry.totalPoints)} pts
      </span>

            <div className="leaderboard-podium-position">
                <strong>{entry.rank}</strong>
            </div>
        </div>
    )
}

export default function LeaderboardPanel({
                                             match,
                                             connectionStatus,
                                         }: LeaderboardPanelProps) {
    const { user } = useAuth()

    const {
        entries,
        loading,
        error,
        updatedAt,
        refresh,
    } = useLeaderboard(
        match,
        connectionStatus,
    )

    const [expanded, setExpanded] =
        useState(false)

    const currentUserEntry =
        entries.find(
            entry => entry.userId === user?.id,
        ) ?? null

    const visibleEntries =
        expanded ? entries : entries.slice(0, 5)

    const topThree = entries.slice(0, 3)

    const podiumEntries =
        topThree.length === 3
            ? [topThree[1], topThree[0], topThree[2]]
            : topThree

    const isLive =
        connectionStatus === 'connected' &&
        !error &&
        !loading

    return (
        <section
            className="leaderboard-panel"
            aria-labelledby="leaderboard-heading"
            aria-busy={loading}
        >
            <div className="leaderboard-header">
                <div className="leaderboard-heading-group">
                    <div className="leaderboard-heading-icon">
                        <Trophy size={22} />
                    </div>

                    <div>
            <span className="leaderboard-eyebrow">
              FAN RANKINGS
            </span>

                        <h2 id="leaderboard-heading">
                            Live leaderboard
                        </h2>
                    </div>
                </div>

                <button
                    type="button"
                    className="leaderboard-refresh"
                    onClick={refresh}
                    aria-label="Refresh leaderboard"
                    title="Refresh leaderboard"
                    disabled={loading}
                >
                    <RefreshCw
                        size={16}
                        className={
                            loading
                                ? 'leaderboard-spinner'
                                : ''
                        }
                    />
                </button>
            </div>

            <div className="leaderboard-meta">
        <span>
          <Users size={13} />

            {formatNumber(entries.length)}
            {' '}
            {entries.length === 1
                ? 'ranked fan'
                : 'ranked fans'}
        </span>

                <span
                    className={`leaderboard-live-status ${
                        isLive
                            ? 'leaderboard-live-active'
                            : ''
                    }`}
                >
          <span className="leaderboard-status-dot" />

                    {loading
                        ? 'Loading'
                        : isLive
                            ? 'Live'
                            : 'Syncing'}
        </span>
            </div>

            {loading ? (
                <div
                    className="leaderboard-state"
                    role="status"
                >
                    <LoaderCircle
                        size={28}
                        className="leaderboard-spinner"
                    />

                    <strong>Loading rankings</strong>

                    <span>
            Calculating the fan standings...
          </span>
                </div>
            ) : error && entries.length === 0 ? (
                <div className="leaderboard-state">
                    <CircleAlert size={28} />

                    <strong>
                        Leaderboard unavailable
                    </strong>

                    <span role="alert">
            {error}
          </span>

                    <button
                        type="button"
                        className="leaderboard-retry"
                        onClick={refresh}
                    >
                        Try again
                    </button>
                </div>
            ) : entries.length === 0 ? (
                <div className="leaderboard-state">
                    <Trophy size={34} />

                    <strong>
                        Be the first to climb the ranks
                    </strong>

                    <span>
            Rankings appear after the first
            prediction is settled.
          </span>
                </div>
            ) : (
                <>
                    {error && (
                        <div
                            className="leaderboard-warning"
                            role="alert"
                        >
                            <CircleAlert size={15} />

                            <span>
                Showing last available rankings.
                Refresh failed.
              </span>
                        </div>
                    )}

                    <div
                        className="leaderboard-podium"
                        style={{
                            gridTemplateColumns:
                                `repeat(${podiumEntries.length}, minmax(0, 1fr))`,
                        }}
                    >
                        {podiumEntries.map(entry => (
                            <PodiumCard
                                key={entry.userId}
                                entry={entry}
                                isCurrentUser={
                                    entry.userId === user?.id
                                }
                            />
                        ))}
                    </div>

                    <div className="leaderboard-table">
                        <div className="leaderboard-table-header">
                            <span>RANK</span>
                            <span>FAN</span>
                            <span>POINTS</span>
                        </div>

                        <ol
                            className="leaderboard-list"
                            aria-label="Fan rankings"
                        >
                            {visibleEntries.map(entry => {
                                const isCurrentUser =
                                    entry.userId === user?.id

                                return (
                                    <li
                                        key={entry.userId}
                                        className={`leaderboard-row ${
                                            isCurrentUser
                                                ? 'leaderboard-row-current'
                                                : ''
                                        }`}
                                    >
                    <span
                        className={`leaderboard-rank ${getRankClass(entry.rank)}`}
                    >
                      #{entry.rank}
                    </span>

                                        <div className="leaderboard-fan">
                                            <div
                                                className="leaderboard-avatar"
                                                aria-hidden="true"
                                            >
                                                {getInitials(entry.name)}
                                            </div>

                                            <div className="leaderboard-fan-details">
                                                <div className="leaderboard-fan-name">
                                                    <strong>
                                                        {entry.name}
                                                    </strong>

                                                    {isCurrentUser && (
                                                        <span className="leaderboard-you">
                              You
                            </span>
                                                    )}
                                                </div>

                                                <span className="leaderboard-fan-stats">
                          {entry.correctPredictions} correct
                                                    {' · '}
                                                    {entry.nearPredictions} near
                        </span>
                                            </div>
                                        </div>

                                        <strong className="leaderboard-points">
                                            {formatNumber(entry.totalPoints)}
                                        </strong>
                                    </li>
                                )
                            })}
                        </ol>
                    </div>

                    {entries.length > 5 && (
                        <button
                            type="button"
                            className="leaderboard-expand"
                            onClick={() =>
                                setExpanded(previous => !previous)
                            }
                            aria-expanded={expanded}
                        >
                            {expanded ? (
                                <>
                                    Show less
                                    <ChevronUp size={16} />
                                </>
                            ) : (
                                <>
                                    View all {entries.length} rankings
                                    <ChevronDown size={16} />
                                </>
                            )}
                        </button>
                    )}
                </>
            )}

            {currentUserEntry && (
                <div className="leaderboard-personal">
                    <div className="leaderboard-personal-heading">
                        <Target size={16} />
                        YOUR PERFORMANCE
                    </div>

                    <div className="leaderboard-personal-grid">
                        <div>
                            <strong>
                                #{currentUserEntry.rank}
                            </strong>
                            <span>Your rank</span>
                        </div>

                        <div>
                            <strong>
                                {formatNumber(
                                    currentUserEntry.totalPoints,
                                )}
                            </strong>
                            <span>Total points</span>
                        </div>

                        <div>
                            <strong>
                                {formatNumber(
                                    currentUserEntry.totalPredictions,
                                )}
                            </strong>
                            <span>Settled picks</span>
                        </div>
                    </div>
                </div>
            )}

            <div className="leaderboard-footer">
        <span>
          Cumulative rankings across match cycles.
          Showing up to 100 fans.
        </span>

                {updatedAt !== null && (
                    <span>
            Updated at{' '}
                        {new Date(updatedAt).toLocaleTimeString()}
          </span>
                )}
            </div>
        </section>
    )
}
