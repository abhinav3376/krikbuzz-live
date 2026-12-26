import { useState } from 'react'

import {
    Sparkles,
    ClipboardList,
    ChevronLeft,
    ChevronRight,
    LoaderCircle,
    CircleAlert,
    CheckCircle2,
} from 'lucide-react'

import type { InningsSummary } from '../../types/summary'

import './InningsSummaryPanel.css'

interface InningsSummaryPanelProps {
    summaries: InningsSummary[]
    loading: boolean
    error: string | null
}

export default function InningsSummaryPanel({
    summaries,
    loading,
    error,
}: InningsSummaryPanelProps) {
    const [selectedId, setSelectedId] =
        useState<number | null>(null)

    const selectedIndex = summaries.findIndex(
        summary => summary.inningsId === selectedId,
    )

    const activeIndex = Math.max(0, selectedIndex)

    const summary = summaries[activeIndex]

    const aiAssisted = summary?.source === 'AI'

    function navigate(direction: number) {
        const nextIndex = activeIndex + direction

        if (nextIndex >= 0 && nextIndex < summaries.length) {
            setSelectedId(
                nextIndex === 0
                    ? null
                    : summaries[nextIndex].inningsId,
            )
        }
    }

    return (
        <section
            className="content-card innings-summary-panel"
            aria-label="Innings highlights"
        >
            <div className="card-header">
                <div>
                    <span className="section-eyebrow">
                        MATCH INTELLIGENCE
                    </span>

                    <h2>Innings highlights</h2>
                </div>

                <Sparkles
                    size={22}
                    className="accent-value"
                    aria-hidden="true"
                />
            </div>

            {loading && !summary && (
                <div className="summary-state" role="status">
                    <LoaderCircle
                        size={22}
                        className="spin"
                        aria-hidden="true"
                    />

                    <p>Loading innings highlights...</p>
                </div>
            )}

            {error && (
                <div className="summary-warning" role="status">
                    <CircleAlert size={16} aria-hidden="true" />

                    <span>
                        {summary
                            ? 'Showing last available highlights.'
                            : 'Highlights temporarily unavailable.'}
                        {' '}Automatic recovery is enabled.
                    </span>
                </div>
            )}

            {!loading && !error && !summary && (
                <div className="summary-state">
                    <ClipboardList size={28} aria-hidden="true" />

                    <strong>Waiting for innings completion</strong>

                    <p>
                        Three match highlights will appear when
                        an innings finishes.
                    </p>
                </div>
            )}

            {summary && (
                <>
                    <div className="summary-meta">
                        <span>
                            Match #{summary.cycleNumber}
                            {' / '}
                            Innings {summary.inningsNumber}
                        </span>

                        <span
                            className={`summary-source ${
                                aiAssisted
                                    ? 'summary-source-ai'
                                    : ''
                            }`}
                            title={
                                aiAssisted
                                    ? summary.model ?? 'AI-assisted'
                                    : 'Generated from stored match statistics'
                            }
                        >
                            {aiAssisted ? (
                                <Sparkles size={13} aria-hidden="true" />
                            ) : (
                                <CheckCircle2 size={13} aria-hidden="true" />
                            )}

                            {aiAssisted
                                ? 'AI-assisted'
                                : 'Factual fallback'}
                        </span>
                    </div>

                    <div className="summary-teams">
                        <strong>{summary.battingTeam}</strong>

                        <span>vs</span>

                        <strong>{summary.bowlingTeam}</strong>
                    </div>

                    <ol className="summary-highlights">
                        {summary.highlights.map((highlight, index) => (
                            <li key={`${summary.inningsId}-${index}`}>
                                <span
                                    className="summary-highlight-number"
                                    aria-hidden="true"
                                >
                                    {String(index + 1).padStart(2, '0')}
                                </span>

                                <p>{highlight}</p>
                            </li>
                        ))}
                    </ol>

                    <div className="summary-navigation">
                        <button
                            type="button"
                            onClick={() => navigate(-1)}
                            disabled={activeIndex === 0}
                            aria-label="View newer innings summary"
                        >
                            <ChevronLeft size={17} aria-hidden="true" />
                            Newer
                        </button>

                        <span>
                            {activeIndex + 1} of {summaries.length}
                        </span>

                        <button
                            type="button"
                            onClick={() => navigate(1)}
                            disabled={
                                activeIndex >= summaries.length - 1
                            }
                            aria-label="View older innings summary"
                        >
                            Older
                            <ChevronRight size={17} aria-hidden="true" />
                        </button>
                    </div>

                    <p className="summary-disclaimer">
                        {aiAssisted
                            ? 'AI-selected highlights grounded in recorded match statistics.'
                            : 'Highlights generated directly from recorded match statistics.'}
                    </p>
                </>
            )}
        </section>
    )
}
