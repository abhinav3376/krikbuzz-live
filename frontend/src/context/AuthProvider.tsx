
import {
    useCallback,
    useEffect,
    useMemo,
    useState,
} from 'react'

import type { ReactNode } from 'react'

import { AuthContext } from './AuthContext'
import { authApi } from '../api/authApi'

import {
    clearSession,
    getTokenExpiration,
    isTokenExpired,
    loadSession,
    saveSession,
} from '../utils/authSession'

import type {
    AuthResponse,
    LoginRequest,
    SignupRequest,
} from '../types/auth'

interface AuthProviderProps {
    children: ReactNode
}

export default function AuthProvider({
                                         children,
                                     }: AuthProviderProps) {
    const [session, setSession] =
        useState<AuthResponse | null>(loadSession)

    const logout = useCallback(() => {
        clearSession()
        setSession(null)
    }, [])

    const authenticate = useCallback(
        (response: AuthResponse) => {
            if (isTokenExpired(response.token)) {
                throw new Error(
                    'The server returned an invalid or expired session.',
                )
            }

            saveSession(response)
            setSession(response)
        },
        [],
    )

    const login = useCallback(
        async (request: LoginRequest) => {
            const response = await authApi.login(request)
            authenticate(response)
        },
        [authenticate],
    )

    const signup = useCallback(
        async (request: SignupRequest) => {
            const response = await authApi.signup(request)
            authenticate(response)
        },
        [authenticate],
    )

    useEffect(() => {
        if (!session) {
            return
        }

        const expiration = getTokenExpiration(session.token)

        function checkExpiration() {
            if (
                expiration === null ||
                expiration <= Date.now()
            ) {
                logout()
            }
        }

        const timer = window.setInterval(
            checkExpiration,
            1000,
        )

        window.addEventListener('focus', checkExpiration)

        document.addEventListener(
            'visibilitychange',
            checkExpiration,
        )

        return () => {
            window.clearInterval(timer)

            window.removeEventListener(
                'focus',
                checkExpiration,
            )

            document.removeEventListener(
                'visibilitychange',
                checkExpiration,
            )
        }
    }, [session, logout])

    const value = useMemo(
        () => ({
            user: session?.user ?? null,
            token: session?.token ?? null,
            isAuthenticated: session !== null,
            isAdmin: session?.user.role === 'ADMIN',
            login,
            signup,
            logout,
        }),
        [session, login, signup, logout],
    )

    return (
        <AuthContext.Provider value={value}>
            {children}
        </AuthContext.Provider>
    )
}
