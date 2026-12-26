import { WifiOff, Clock3, RefreshCw } from 'lucide-react'

import './OfflineBanner.css'

interface OfflineBannerProps {
    online: boolean
    savedAt: number | null
    hasScorecard: boolean
}

export default function OfflineBanner({
    online,
    savedAt,
    hasScorecard,
}: OfflineBannerProps) {
    return (
        <section
            className="offline-banner"
            role="status"
            aria-live="polite"
        >
            <div className="offline-banner-icon">
                {online ? (
                    <RefreshCw size={22} />
                ) : (
                    <WifiOff size={22} />
                )}
            </div>

            <div className="offline-banner-content">
                <strong>
                    {online
                        ? 'Live connection interrupted'
                        : 'You are offline'}
                </strong>

                <p>
                    {hasScorecard
                        ? 'Showing the last available scorecard. Scores are not updating live.'
                        : 'No saved scorecard is available yet.'}
                </p>

                {hasScorecard && savedAt !== null && (
                    <span className="offline-timestamp">
                        <Clock3 size={14} />

                        Last saved:{' '}
                        {new Date(savedAt).toLocaleString()}
                    </span>
                )}

                <span className="offline-recovery">
                    Live updates will resume automatically
                    when the connection is restored.
                </span>
            </div>
        </section>
    )
}
