
import { useState } from 'react'

import {
    LogIn,
    LogOut,
    ShieldCheck,
    UserRound,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'
import { cleanupPushOnLogout } from '../../utils/pushLifecycle'
import AuthModal from './AuthModal'

import './HeaderAuth.css'

export default function HeaderAuth() {
    const {
        user,
        isAuthenticated,
        isAdmin,
        token,
        logout,
    } = useAuth()

    const [modalOpen, setModalOpen] = useState(false)

    const [signingOut, setSigningOut] = useState(false)

    async function handleLogout() {

        if (signingOut) {
            return
        }

        setSigningOut(true)

        try {

            if (user && token) {
                await cleanupPushOnLogout(user.id, token)
            }

        } catch {

            console.warn(
                'Wicket notification cleanup could not be confirmed.',
            )

        } finally {

            logout()
            setSigningOut(false)
        }
    }

    const initials = user?.name
        .trim()
        .split(/\s+/)
        .slice(0, 2)
        .map(part => part.charAt(0).toUpperCase())
        .join('') || 'U'

    return (
        <div className="header-auth">
            {isAuthenticated && user ? (
                <div className="header-user">
                    <div
                        className={`user-avatar ${isAdmin ? 'admin-avatar' : ''}`}
                        aria-hidden="true"
                    >
                        {initials}
                    </div>

                    <div className="header-user-info">
            <span
                className="header-user-name"
                title={user.name}
            >
              {user.name}
            </span>

                        <span
                            className={`header-user-role ${isAdmin ? 'admin-role' : ''}`}
                        >
              {isAdmin ? (
                  <ShieldCheck size={12} />
              ) : (
                  <UserRound size={12} />
              )}

                            {isAdmin ? 'Administrator' : 'Cricket fan'}
            </span>
                    </div>

                    <button
                        type="button"
                        className="header-logout"
                        aria-label="Sign out"
                        title="Sign out"
                        disabled={signingOut}
                        aria-busy={signingOut}
                        onClick={() => void handleLogout()}
                    >
                        <LogOut size={18} />
                    </button>
                </div>
            ) : (
                <button
                    type="button"
                    className="header-signin"
                    onClick={() => setModalOpen(true)}
                >
                    <LogIn size={17} />
                    <span>Sign in</span>
                </button>
            )}

            {modalOpen && (
                <AuthModal
                    onClose={() => setModalOpen(false)}
                />
            )}
        </div>
    )
}
