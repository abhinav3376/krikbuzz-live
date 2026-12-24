
import { useState } from 'react'

import {
    Target,
    Shield,
    Activity,
    Zap,
    LockKeyhole,
    Trophy,
    CheckCircle2,
    CircleAlert,
    LoaderCircle,
    RefreshCw,
    Clock3,
    LogIn,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'
import { usePredictions } from '../../hooks/usePredictions'
import AuthModal from '../auth/AuthModal'
import PredictionHistory from './PredictionHistory'

import type {
    PredictionBucket,
} from '../../types/prediction'

import './PredictionPanel.css'

interface PredictionPanelProps {
    matchId: string
}

const BUCKETS = [
    {
        value: '0-5',
        label: '0–5',
        description: 'Quiet over',
        icon: Shield,
    },
    {
        value: '6-10',
        label: '6–10',
        description: 'Balanced over',
        icon: Activity,
    },
    {
        value: '11+',
        label: '11+',
        description: 'Big over',
        icon: Zap,
    },
] as const

function PredictionContent({
                               matchId,
                           }: PredictionPanelProps) {
    const { isAuthenticated } = useAuth()

    const {
        window,
        predictions,
        currentPrediction,
        loading,
        error,
        submitting,
        submissionError,
        submissionSuccess,
        submitPrediction,
        clearSubmissionFeedback,
        refresh,
    } = usePredictions(matchId)

    const [selection, setSelection] = useState<{
        key: string
        bucket: PredictionBucket
    } | null>(null)

    const [authModalOpen, setAuthModalOpen] =
        useState(false)

    const windowKey = window
        ? `${matchId}:${window.cycleNumber}:${window.innings}:${window.over}`
        : ''

    const selectedBucket =
        selection?.key === windowKey
            ? selection.bucket
            : null

    const isOpen =
        window?.open === true &&
        window.over !== null

    const canSelect =
        isOpen &&
        !loading &&
        !error &&
        !submitting &&
        !currentPrediction

    function selectBucket(bucket: PredictionBucket) {
        if (!canSelect) {
            return
        }

        clearSubmissionFeedback()

        setSelection({
            key: windowKey,
            bucket,
        })
    }

    async function handleSubmit() {
        if (!isAuthenticated) {
            setAuthModalOpen(true)
            return
        }

        if (!selectedBucket || !canSelect) {
            return
        }

        await submitPrediction(selectedBucket)
    }

    return (
        <section
            className="prediction-panel"
            aria-labelledby="prediction-heading"
            aria-busy={loading || submitting}
        >
            <div className="prediction-header">
                <div className="prediction-heading-group">
                    <div className="prediction-heading-icon">
                        <Target size={22} />
                    </div>

                    <div>
            <span className="prediction-eyebrow">
              FAN CHALLENGE
            </span>

                        <h2 id="prediction-heading">
                            Predict the next over
                        </h2>
                    </div>
                </div>

                <span
                    className={`prediction-status ${
                        loading || error
                            ? 'prediction-status-waiting'
                            : isOpen
                                ? 'prediction-status-open'
                                : 'prediction-status-closed'
                    }`}
                >
          <span className="prediction-status-dot" />

                    {loading
                        ? 'Loading'
                        : error
                            ? 'Unavailable'
                            : isOpen
                                ? 'Open'
                                : 'Closed'}
        </span>
            </div>

            {loading ? (
                <div
                    className="prediction-state"
                    role="status"
                >
                    <LoaderCircle
                        className="prediction-spinner"
                        size={26}
                    />

                    <strong>Finding the next over</strong>

                    <span>
            Syncing with the live match...
          </span>
                </div>
            ) : error ? (
                <div className="prediction-state">
                    <CircleAlert size={26} />

                    <strong>
                        Predictions temporarily unavailable
                    </strong>

                    <span role="alert">{error}</span>

                    <button
                        type="button"
                        className="prediction-retry"
                        onClick={() => void refresh()}
                    >
                        <RefreshCw size={15} />
                        Try again
                    </button>
                </div>
            ) : !isOpen ? (
                <div className="prediction-state">
                    <LockKeyhole size={28} />

                    <strong>
                        Prediction window closed
                    </strong>

                    <span>
            The next available over will appear
            automatically.
          </span>
                </div>
            ) : (
                <>
                    <div className="prediction-over-banner">
                        <div>
              <span className="prediction-eyebrow">
                UPCOMING OVER
              </span>

                            <div className="prediction-over-number">
                                Over {window.over}
                            </div>

                            <span className="prediction-match-meta">
                Innings {window.innings}
                                {' · '}
                                Match #{window.cycleNumber}
              </span>
                        </div>

                        <div className="prediction-target-art">
                            <Target size={70} strokeWidth={1} />
                        </div>
                    </div>

                    <p className="prediction-question">
                        How many runs will be scored?
                    </p>

                    <div
                        className="prediction-buckets"
                        role="group"
                        aria-label="Select predicted runs"
                    >
                        {BUCKETS.map(bucket => {
                            const Icon = bucket.icon

                            const active =
                                currentPrediction
                                    ? currentPrediction.bucket === bucket.value
                                    : selectedBucket === bucket.value

                            return (
                                <button
                                    key={bucket.value}
                                    type="button"
                                    className={`prediction-bucket ${
                                        active
                                            ? 'prediction-bucket-selected'
                                            : ''
                                    }`}
                                    disabled={!canSelect}
                                    aria-pressed={active}
                                    onClick={() =>
                                        selectBucket(bucket.value)
                                    }
                                >
                                    <Icon
                                        size={22}
                                        className="prediction-bucket-icon"
                                    />

                                    <strong>{bucket.label}</strong>

                                    <span className="prediction-bucket-unit">
                    RUNS
                  </span>

                                    <span className="prediction-bucket-description">
                    {bucket.description}
                  </span>

                                    {active && (
                                        <CheckCircle2
                                            className="prediction-bucket-check"
                                            size={14}
                                        />
                                    )}
                                </button>
                            )
                        })}
                    </div>

                    {currentPrediction ? (
                        <div
                            className="prediction-locked-message"
                            role="status"
                        >
                            <CheckCircle2 size={21} />

                            <div>
                                <strong>Prediction locked in!</strong>

                                <span>
                  Your pick: {currentPrediction.bucket} runs.
                  Results arrive when the over ends.
                </span>
                            </div>
                        </div>
                    ) : (
                        <button
                            type="button"
                            className="prediction-submit"
                            disabled={
                                submitting ||
                                (isAuthenticated && !selectedBucket)
                            }
                            onClick={() => void handleSubmit()}
                        >
                            {submitting ? (
                                <>
                                    <LoaderCircle
                                        size={18}
                                        className="prediction-spinner"
                                    />
                                    Locking prediction...
                                </>
                            ) : !isAuthenticated ? (
                                <>
                                    <LogIn size={18} />
                                    Sign in to predict
                                </>
                            ) : (
                                <>
                                    <LockKeyhole size={18} />
                                    Lock in prediction
                                </>
                            )}
                        </button>
                    )}
                </>
            )}

            {submissionError && (
                <div
                    className="prediction-feedback prediction-feedback-error"
                    role="alert"
                >
                    <CircleAlert size={17} />
                    <span>{submissionError}</span>
                </div>
            )}

            {submissionSuccess && !currentPrediction && (
                <div
                    className="prediction-feedback prediction-feedback-success"
                    role="status"
                >
                    <CheckCircle2 size={17} />
                    <span>{submissionSuccess}</span>
                </div>
            )}

            <div className="prediction-rewards">
                <div className="prediction-rewards-heading">
                    <Trophy size={15} />
                    SCORING RULES
                </div>

                <div className="prediction-reward-grid">
                    <div className="prediction-reward">
                        <strong className="prediction-points-correct">
                            +10
                        </strong>
                        <span>Correct</span>
                    </div>

                    <div className="prediction-reward">
                        <strong className="prediction-points-near">
                            +3
                        </strong>
                        <span>Near miss</span>
                    </div>

                    <div className="prediction-reward">
                        <strong>0</strong>
                        <span>Incorrect</span>
                    </div>
                </div>
            </div>

            <div className="prediction-footer">
                <Clock3 size={14} />

                <span>
          Predictions lock when the first delivery
          of the over begins.
        </span>
            </div>

            {isAuthenticated && (
                <PredictionHistory
                    predictions={predictions}
                    loading={loading}
                    error={error}
                    refresh={refresh}
                />
            )}

            {authModalOpen && (
                <AuthModal
                    onClose={() => setAuthModalOpen(false)}
                />
            )}
        </section>
    )
}

export default function PredictionPanel({
                                            matchId,
                                        }: PredictionPanelProps) {
    const { user, token } = useAuth()

    return (
        <PredictionContent
            key={`${matchId}:${user?.id ?? 'guest'}:${token ?? ''}`}
            matchId={matchId}
        />
    )
}
