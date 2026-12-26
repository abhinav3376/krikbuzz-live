
import {
    Activity,
    CircleDot,
    Target,
    TrendingUp,
    Users,
} from 'lucide-react'

import type { Ball, Match } from '../../types/match'

import {
    getBallLabel,
    getBallCategory,
} from '../../utils/ball'

interface ScoreboardProps {
    match: Match
    balls: Ball[]
    offline?: boolean
}

function getTeamFlag(team: string): string {
    switch (team.toLowerCase()) {
        case 'india':
            return '🇮🇳'
        case 'australia':
            return '🇦🇺'
        default:
            return '🏏'
    }
}

export default function Scoreboard({
                                       match,
                                       balls,
                                       offline = false,
                                   }: ScoreboardProps) {
    const totalLegalBalls = match.oversPerInnings * 6

    const progress = Math.min(
        100,
        (match.legalBalls / totalLegalBalls) * 100,
    )

    const ballsRemaining = Math.max(
        0,
        totalLegalBalls - match.legalBalls,
    )

    const runsRequired =
        match.target !== null
            ? Math.max(0, match.target - match.runs)
            : null

    const recentBalls = balls
        .filter(
            ball =>
                ball.cycleNumber === match.cycleNumber &&
                ball.innings === match.innings,
        )
        .slice(-8)

    return (
        <section
            className="scoreboard"
            aria-label={offline ? "Saved match scoreboard" : "Live match scoreboard"}
        >
            <div className="scoreboard-header">
                <div className="match-meta">
          <span className={offline ? "live-badge saved-score-badge" : "live-badge"}>
            {!offline && <span className="live-dot" />}
              {offline ? "SAVED SCORECARD" : match.status}
          </span>

                    <span className="meta-divider" />

                    <span>T20</span>

                    <span className="meta-divider" />

                    <span>Innings {match.innings}</span>
                </div>

                <span className="cycle-badge">
          Match #{match.cycleNumber}
        </span>
            </div>

            <div className="scoreboard-teams">
                <div className="batting-team">
                    <div className="team-heading">
            <span className="team-flag">
              {getTeamFlag(match.battingTeam)}
            </span>

                        <div>
                            <h2>{match.battingTeam}</h2>
                            <span className="batting-label">
                <Activity size={12} />
                BATTING
              </span>
                        </div>
                    </div>

                    <div className="score-line">
            <span className="main-score">
              {match.runs}/{match.wickets}
            </span>

                        <span className="score-overs">
              ({match.overs})
            </span>
                    </div>
                </div>

                <div className="versus-label">VS</div>

                <div className="bowling-team">
                    <div className="team-heading">
            <span className="team-flag">
              {getTeamFlag(match.bowlingTeam)}
            </span>

                        <div>
                            <h2>{match.bowlingTeam}</h2>
                            <span className="bowling-label">
                BOWLING
              </span>
                        </div>
                    </div>

                    <p className="opponent-description">
                        {match.innings === 1
                            ? 'Yet to bat'
                            : match.target !== null
                                ? `Target: ${match.target}`
                                : 'First innings completed'}
                    </p>
                </div>
            </div>

            <div className="innings-progress">
                <div className="progress-labels">
                    <span>Innings progress</span>

                    <span>
            {match.overs} / {match.oversPerInnings} overs
          </span>
                </div>

                <div
                    className="progress-track"
                    role="progressbar"
                    aria-label="Innings progress"
                    aria-valuenow={match.legalBalls}
                    aria-valuemin={0}
                    aria-valuemax={totalLegalBalls}
                >
                    <div
                        className="progress-fill"
                        style={{ width: `${progress}%` }}
                    />
                </div>
            </div>

            {runsRequired !== null && (
                <div className="chase-banner">
                    <Target size={19} />

                    <span>
            {match.battingTeam} need{' '}
                        <strong>{runsRequired} runs</strong> from{' '}
                        <strong>{ballsRemaining} balls</strong>
          </span>
                </div>
            )}

            <div className="score-stats">
                <div className="score-stat">
                    <div className="stat-label">
                        <TrendingUp size={15} />
                        Current run rate
                    </div>

                    <strong className="accent-value">
                        {match.runRate.toFixed(2)}
                    </strong>
                </div>

                <div className="score-stat">
                    <div className="stat-label">
                        <CircleDot size={15} />
                        Balls remaining
                    </div>

                    <strong>{ballsRemaining}</strong>
                </div>

                <div className="score-stat">
                    <div className="stat-label">
                        <Users size={15} />
                        Wickets lost
                    </div>

                    <strong>{match.wickets}/10</strong>
                </div>
            </div>

            <div className="playing-details">
                <div className="player-detail">
                    <span>Striker</span>
                    <strong>
                        {match.striker ?? 'Updating…'}
                        {match.striker && (
                            <span className="striker-star"> *</span>
                        )}
                    </strong>
                </div>

                <div className="player-detail">
                    <span>Non-striker</span>
                    <strong>
                        {match.nonStriker ?? 'Updating…'}
                    </strong>
                </div>

                <div className="player-detail">
                    <span>Bowler</span>
                    <strong>
                        {match.bowler ?? 'Updating…'}
                    </strong>
                </div>
            </div>

            <div className="recent-deliveries">
        <span className="section-eyebrow">
          Recent deliveries
        </span>

                {recentBalls.length > 0 ? (
                    <div className="ball-list">
                        {recentBalls.map(ball => (
                            <span
                                key={ball.seq}
                                className={`ball-chip ball-${getBallCategory(ball)}`}
                                title={`Delivery ${ball.seq}: ${getBallLabel(ball)}`}
                            >
                {getBallLabel(ball)}
              </span>
                        ))}
                    </div>
                ) : (
                    <p className="muted-text">
                        Waiting for the first delivery.
                    </p>
                )}
            </div>
        </section>
    )
}
