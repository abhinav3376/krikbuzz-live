
import { useState } from 'react'

import {
    History,
    Clock3,
    CheckCircle2,
    Target,
    CircleX,
    Ban,
    CircleAlert,
    LoaderCircle,
    ChevronDown,
    ChevronUp,
    RefreshCw,
} from 'lucide-react'

import type {
    Prediction,
} from '../../types/prediction'

import './PredictionHistory.css'

interface PredictionHistoryProps {
    predictions: Prediction[]
    loading: boolean
    error: string | null
    refresh: () => Promise<void>
}

function getPredictionResult(prediction: Prediction) {
    if (prediction.status === 'PENDING') {
        return {
            label: 'Pending',
            className: 'history-pending',
            icon: Clock3,
            points: '—',
        }
    }

    if (prediction.status === 'CANCELLED') {
        return {
            label: 'Cancelled',
            className: 'history-cancelled',
            icon: Ban,
            points: '—',
        }
    }

    if (prediction.points === 10) {
        return {
            label: 'Correct',
            className: 'history-correct',
            icon: CheckCircle2,
            points: '+10',
        }
    }

    if (prediction.points === 3) {
        return {
            label: 'Near miss',
            className: 'history-near',
            icon: Target,
            points: '+3',
        }
    }

    return {
        label: 'Incorrect',
        className: 'history-incorrect',
        icon: CircleX,
        points: '0',
    }
}

function formatBucket(bucket: string): string {
    return bucket.replace('-', '–')
}

export default function PredictionHistory({
                                              predictions,
                                              loading,
                                              error,
                                              refresh,
                                          }: PredictionHistoryProps) {
    const [expanded, setExpanded] = useState(false)

    const settledPredictions = predictions.filter(
        prediction => prediction.status === 'SCORED',
    )

    const pendingCount = predictions.filter(
        prediction => prediction.status === 'PENDING',
    ).length

    const totalPoints = settledPredictions.reduce(
        (sum, prediction) => sum + prediction.points,
        0,
    )

    const correctCount = settledPredictions.filter(
        prediction => prediction.points === 10,
    ).length

    const visiblePredictions = expanded
        ? predictions
        : predictions.slice(0, 5)

    return (
        <section
            className="prediction-history"
            aria-labelledby="prediction-history-heading"
            aria-busy={loading}
        >
            <div className="history-header">
                <div className="history-heading-group">
                    <div className="history-heading-icon">
                        <History size={21} />
                    </div>

                    <div>
            <span className="history-eyebrow">
              YOUR ACTIVITY
            </span>

                        <h3 id="prediction-history-heading">
                            Prediction history
                        </h3>
                    </div>
                </div>

                <button
                    type="button"
                    className="history-refresh"
                    onClick={() => void refresh()}
                    disabled={loading}
                    aria-label="Refresh prediction history"
                    title="Refresh prediction history"
                >
                    <RefreshCw
                        size={16}
                        className={loading ? 'history-spinner' : ''}
                    />
                </button>
            </div>

            {loading ? (
                <div className="history-state" role="status">
                    <LoaderCircle
                        size={25}
                        className="history-spinner"
                    />

                    <strong>Loading your predictions</strong>
                </div>
            ) : error && predictions.length === 0 ? (
                <div className="history-state">
                    <CircleAlert size={26} />

                    <strong>History unavailable</strong>

                    <span role="alert">{error}</span>

                    <button
                        type="button"
                        className="history-retry"
                        onClick={() => void refresh()}
                    >
                        Try again
                    </button>
                </div>
            ) : predictions.length === 0 ? (
                <div className="history-state">
                    <History size={30} />

                    <strong>No predictions yet</strong>

                    <span>
            Make your first prediction to start
            tracking your results.
          </span>
                </div>
            ) : (
                <>
                    {error && (
                        <div className="history-warning" role="alert">
                            <CircleAlert size={15} />

                            <span>
                Showing last available results.
                Refresh failed.
              </span>
                        </div>
                    )}

                    <div className="history-summary">
                        <div className="history-summary-stat">
                            <strong>{predictions.length}</strong>
                            <span>Recent picks</span>
                        </div>

                        <div className="history-summary-stat">
                            <strong>{totalPoints.toLocaleString()}</strong>
                            <span>Recent points</span>
                        </div>

                        <div className="history-summary-stat">
                            <strong>{correctCount}</strong>
                            <span>Correct</span>
                        </div>
                    </div>

                    {pendingCount > 0 && (
                        <div className="history-pending-notice">
                            <Clock3 size={14} />

                            <span>
                {pendingCount}{' '}
                                {pendingCount === 1
                                    ? 'prediction awaiting result'
                                    : 'predictions awaiting results'}
              </span>
                        </div>
                    )}

                    <ul
                        className="history-list"
                        aria-label="Recent prediction results"
                    >
                        {visiblePredictions.map(prediction => {
                            const result =
                                getPredictionResult(prediction)

                            const ResultIcon = result.icon

                            return (
                                <li
                                    key={prediction.id}
                                    className={`history-row ${result.className}`}
                                >
                                    <div className="history-result-icon">
                                        <ResultIcon size={18} />
                                    </div>

                                    <div className="history-row-details">
                                        <div className="history-over-heading">
                                            <strong>
                                                Over {prediction.over}
                                            </strong>

                                            <span className="history-bucket">
                        {formatBucket(prediction.bucket)} runs
                      </span>
                                        </div>

                                        <span className="history-match-meta">
                      Match #{prediction.cycleNumber}
                                            {' · '}
                                            Innings {prediction.innings}
                    </span>

                                        <span className="history-result-label">
                      {result.label}
                    </span>
                                    </div>

                                    <div className="history-row-points">
                                        <strong>{result.points}</strong>

                                        {prediction.status === 'SCORED' && (
                                            <span>PTS</span>
                                        )}
                                    </div>
                                </li>
                            )
                        })}
                    </ul>

                    {predictions.length > 5 && (
                        <button
                            type="button"
                            className="history-expand"
                            aria-expanded={expanded}
                            onClick={() =>
                                setExpanded(previous => !previous)
                            }
                        >
                            {expanded ? (
                                <>
                                    Show less
                                    <ChevronUp size={16} />
                                </>
                            ) : (
                                <>
                                    View all {predictions.length} recent picks
                                    <ChevronDown size={16} />
                                </>
                            )}
                        </button>
                    )}
                </>
            )}

            <p className="history-footer">
                Latest 50 predictions across match cycles.
                Results update automatically.
            </p>
        </section>
    )
}
