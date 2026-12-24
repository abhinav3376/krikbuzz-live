
import { useEffect, useRef, useState } from 'react'
import type { FormEvent } from 'react'

import {
    Activity,
    ArrowRight,
    Eye,
    EyeOff,
    LoaderCircle,
    LockKeyhole,
    Mail,
    UserRound,
    X,
} from 'lucide-react'

import { useAuth } from '../../hooks/useAuth'

import './AuthModal.css'

interface AuthModalProps {
    onClose: () => void
}

type AuthMode = 'login' | 'signup'

export default function AuthModal({
                                      onClose,
                                  }: AuthModalProps) {
    const { login, signup } = useAuth()

    const [mode, setMode] = useState<AuthMode>('login')
    const [name, setName] = useState('')
    const [email, setEmail] = useState('')
    const [password, setPassword] = useState('')
    const [showPassword, setShowPassword] = useState(false)
    const [loading, setLoading] = useState(false)
    const [error, setError] = useState('')

    const dialogRef = useRef<HTMLDialogElement>(null)

    const isSignup = mode === 'signup'

    useEffect(() => {
        const dialog = dialogRef.current

        if (!dialog) {
            return
        }

        const previousFocus =
            document.activeElement as HTMLElement | null

        const previousOverflow =
            document.body.style.overflow

        dialog.showModal()
        document.body.style.overflow = 'hidden'

        return () => {
            dialog.close()
            document.body.style.overflow = previousOverflow
            previousFocus?.focus()
        }
    }, [])

    function changeMode(nextMode: AuthMode) {
        setMode(nextMode)
        setError('')
        setPassword('')
        setShowPassword(false)
    }

    async function handleSubmit(
        event: FormEvent<HTMLFormElement>,
    ) {
        event.preventDefault()

        if (loading) {
            return
        }

        setError('')

        if (isSignup && !name.trim()) {
            setError('Please enter your name.')
            return
        }

        if (
            isSignup &&
            password.length < 8
        ) {
            setError(
                'Password must contain at least 8 characters.',
            )
            return
        }

        if (
            new TextEncoder().encode(password).length > 72
        ) {
            setError('Password must not exceed 72 bytes.')
            return
        }

        setLoading(true)

        try {
            if (isSignup) {
                await signup({
                    name: name.trim(),
                    email: email.trim(),
                    password,
                })
            } else {
                await login({
                    email: email.trim(),
                    password,
                })
            }

            onClose()
        } catch (cause) {
            setError(
                cause instanceof Error
                    ? cause.message
                    : 'Authentication failed. Please try again.',
            )
        } finally {
            setLoading(false)
        }
    }

    return (
        <dialog
            ref={dialogRef}
            className="auth-dialog"
            aria-labelledby="auth-title"
            onCancel={(event) => {
                event.preventDefault()

                if (!loading) {
                    onClose()
                }
            }}
            onClick={(event) => {
                if (
                    event.target === event.currentTarget &&
                    !loading
                ) {
                    onClose()
                }
            }}
        >
            <section className="auth-card">
                <button
                    type="button"
                    className="auth-close"
                    aria-label="Close authentication"
                    disabled={loading}
                    onClick={onClose}
                >
                    <X size={21} />
                </button>

                <div className="auth-heading">
                    <div className="auth-logo">
                        <Activity size={30} strokeWidth={2.5} />
                    </div>

                    <span className="auth-eyebrow">
            JOIN THE ACTION
          </span>

                    <h2 id="auth-title">
                        {isSignup
                            ? 'Become part of the game.'
                            : 'Welcome to the game.'}
                    </h2>

                    <p>
                        Predict. Compete. Celebrate every ball.
                    </p>
                </div>

                <div
                    className="auth-mode-switch"
                    role="group"
                    aria-label="Authentication mode"
                >
                    <button
                        type="button"
                        aria-pressed={!isSignup}
                        className={!isSignup ? 'active' : ''}
                        disabled={loading}
                        onClick={() => changeMode('login')}
                    >
                        Sign in
                    </button>

                    <button
                        type="button"
                        aria-pressed={isSignup}
                        className={isSignup ? 'active' : ''}
                        disabled={loading}
                        onClick={() => changeMode('signup')}
                    >
                        Create account
                    </button>
                </div>

                <form
                    className="auth-form"
                    onSubmit={handleSubmit}
                    aria-busy={loading}
                >
                    {isSignup && (
                        <div className="auth-field">
                            <label htmlFor="auth-name">
                                Full name
                            </label>

                            <div className="auth-input-wrap">
                                <UserRound size={18} />

                                <input
                                    id="auth-name"
                                    type="text"
                                    placeholder="Your name"
                                    autoComplete="name"
                                    maxLength={100}
                                    required
                                    disabled={loading}
                                    value={name}
                                    onChange={(event) =>
                                        setName(event.target.value)
                                    }
                                />
                            </div>
                        </div>
                    )}

                    <div className="auth-field">
                        <label htmlFor="auth-email">
                            Email address
                        </label>

                        <div className="auth-input-wrap">
                            <Mail size={18} />

                            <input
                                id="auth-email"
                                type="email"
                                placeholder="you@example.com"
                                autoComplete="email"
                                maxLength={255}
                                required
                                disabled={loading}
                                value={email}
                                onChange={(event) =>
                                    setEmail(event.target.value)
                                }
                            />
                        </div>
                    </div>

                    <div className="auth-field">
                        <label htmlFor="auth-password">
                            Password
                        </label>

                        <div className="auth-input-wrap">
                            <LockKeyhole size={18} />

                            <input
                                id="auth-password"
                                type={showPassword ? 'text' : 'password'}
                                placeholder={
                                    isSignup
                                        ? 'At least 8 characters'
                                        : 'Enter your password'
                                }
                                autoComplete={
                                    isSignup
                                        ? 'new-password'
                                        : 'current-password'
                                }
                                minLength={isSignup ? 8 : undefined}
                                maxLength={72}
                                required
                                disabled={loading}
                                value={password}
                                onChange={(event) =>
                                    setPassword(event.target.value)
                                }
                            />

                            <button
                                type="button"
                                className="auth-password-toggle"
                                aria-label={
                                    showPassword
                                        ? 'Hide password'
                                        : 'Show password'
                                }
                                disabled={loading}
                                onClick={() =>
                                    setShowPassword((previous) => !previous)
                                }
                            >
                                {showPassword
                                    ? <EyeOff size={18} />
                                    : <Eye size={18} />}
                            </button>
                        </div>

                        {isSignup && (
                            <span className="auth-field-hint">
                Use at least 8 characters.
              </span>
                        )}
                    </div>

                    {error && (
                        <div className="auth-error" role="alert">
                            {error}
                        </div>
                    )}

                    <button
                        type="submit"
                        className="auth-submit"
                        disabled={loading}
                    >
                        {loading ? (
                            <>
                                <LoaderCircle
                                    size={19}
                                    className="auth-spinner"
                                />
                                {isSignup
                                    ? 'Creating account...'
                                    : 'Signing in...'}
                            </>
                        ) : (
                            <>
                                {isSignup
                                    ? 'Create my account'
                                    : 'Sign in'}
                                <ArrowRight size={19} />
                            </>
                        )}
                    </button>
                </form>

                <div className="auth-footer">
                    <p>
                        {isSignup
                            ? 'Already have an account?'
                            : 'New to Krikbuzz Live?'}
                        {' '}
                        <button
                            type="button"
                            disabled={loading}
                            onClick={() =>
                                changeMode(isSignup ? 'login' : 'signup')
                            }
                        >
                            {isSignup ? 'Sign in' : 'Join now'}
                        </button>
                    </p>

                    <div className="auth-footer-divider" />

                    <span>
            Watch live cricket for free. Sign in to
            predict, compete and join the conversation.
          </span>
                </div>
            </section>
        </dialog>
    )
}
