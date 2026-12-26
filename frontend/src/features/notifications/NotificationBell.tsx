import { useState } from 'react'

import {
    Bell,
    BellRing,
    BellOff,
    LoaderCircle,
    X,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'
import { usePushNotifications } from '../../hooks/usePushNotifications'

import './NotificationBell.css'

interface NotificationBellProps {
    matchId: string
}

export default function NotificationBell({
    matchId,
}: NotificationBellProps) {

    const { isAuthenticated } = useAuth()

    const [open, setOpen] = useState(false)

    const {
        supported,
        available,
        subscribed,
        permission,
        loading,
        busy,
        error,
        enable,
        disable,
    } = usePushNotifications(matchId)

    const disabled =
        loading ||
        busy ||
        !isAuthenticated ||
        (!subscribed && (
            !supported ||
            !available ||
            permission === 'denied'
        ))

    let description =
        'Get wicket alerts even when you are away from the match.'

    if (!supported) {
        description =
            'This browser does not support Web Push notifications.'
    } else if (loading) {
        description =
            'Checking notification availability...'
    } else if (!isAuthenticated) {
        description =
            'Sign in to enable free wicket alerts.'
    } else if (subscribed) {
        description =
            'Wicket alerts are enabled on this browser.'
    } else if (!available) {
        description =
            'Wicket notifications are currently unavailable.'
    } else if (permission === 'denied') {
        description =
            'Allow notifications in your browser site settings.'
    }

    return (
        <div className="notification-control">

            <button
                type="button"
                className={`notification-bell ${subscribed ? 'notification-bell-active' : ''}`}
                aria-label="Wicket notification settings"
                aria-expanded={open}
                aria-controls="wicket-notification-panel"
                title={subscribed ? 'Wicket alerts enabled' : 'Wicket alerts'}
                onClick={() => setOpen(value => !value)}
            >
                {subscribed ? (
                    <BellRing size={19} />
                ) : (
                    <Bell size={19} />
                )}

                {subscribed && (
                    <span
                        className="notification-active-dot"
                        aria-hidden="true"
                    />
                )}
            </button>

            {open && (
                <section
                    id="wicket-notification-panel"
                    className="notification-popover"
                    aria-label="Wicket notification settings"
                    onKeyDown={event => {
                        if (event.key === 'Escape') {
                            setOpen(false)
                        }
                    }}
                >
                    <div className="notification-heading">

                        <div className="notification-heading-icon">
                            <BellRing size={21} />
                        </div>

                        <div>
                            <h3>Wicket alerts</h3>
                            <span>Free browser notifications</span>
                        </div>

                        <button
                            type="button"
                            className="notification-close"
                            aria-label="Close notification settings"
                            onClick={() => setOpen(false)}
                        >
                            <X size={18} />
                        </button>
                    </div>

                    <p className="notification-description">
                        {description}
                    </p>

                    <div
                        className="notification-state"
                        role="status"
                    >
                        <span
                            className={`notification-state-dot ${subscribed ? 'notification-state-active' : ''}`}
                        />

                        {subscribed ? 'Enabled' : 'Disabled'}
                    </div>

                    {error && (
                        <p
                            className="notification-error"
                            role="alert"
                        >
                            {error}
                        </p>
                    )}

                    <button
                        type="button"
                        className={`notification-action ${subscribed ? 'notification-action-disable' : ''}`}
                        disabled={disabled}
                        onClick={() => {
                            if (subscribed) {
                                void disable()
                            } else {
                                void enable()
                            }
                        }}
                    >
                        {busy || loading ? (
                            <LoaderCircle
                                size={17}
                                className="spin"
                            />
                        ) : subscribed ? (
                            <BellOff size={17} />
                        ) : (
                            <BellRing size={17} />
                        )}

                        {busy
                            ? 'Updating alerts...'
                            : loading
                                ? 'Checking availability...'
                                : subscribed
                                    ? 'Disable wicket alerts'
                                    : 'Enable wicket alerts'}
                    </button>

                    <p className="notification-footnote">
                        Alerts depend on browser support, permission
                        and internet connectivity.
                    </p>
                </section>
            )}
        </div>
    )
}
