
import type { AuthResponse } from '../types/auth'

const SESSION_KEY = 'krikbuzz.auth.session'

export function getTokenExpiration(
    token: string,
): number | null {
    try {
        const parts = token.split('.')

        if (parts.length !== 3) {
            return null
        }

        const base64 = parts[1]
            .replace(/-/g, '+')
            .replace(/_/g, '/')

        const padded = base64.padEnd(
            Math.ceil(base64.length / 4) * 4,
            '=',
        )

        const payload: unknown = JSON.parse(atob(padded))

        if (
            typeof payload !== 'object' ||
            payload === null ||
            !('exp' in payload) ||
            typeof payload.exp !== 'number' ||
            !Number.isFinite(payload.exp)
        ) {
            return null
        }

        return payload.exp * 1000
    } catch {
        return null
    }
}

export function isTokenExpired(token: string): boolean {
    const expiration = getTokenExpiration(token)

    return expiration === null || expiration <= Date.now()
}

function isAuthResponse(
    value: unknown,
): value is AuthResponse {
    if (typeof value !== 'object' || value === null) {
        return false
    }

    const session = value as Record<string, unknown>

    if (
        typeof session.token !== 'string' ||
        typeof session.user !== 'object' ||
        session.user === null
    ) {
        return false
    }

    const user = session.user as Record<string, unknown>

    return (
        typeof user.id === 'number' &&
        Number.isSafeInteger(user.id) &&
        user.id > 0 &&
        typeof user.name === 'string' &&
        typeof user.email === 'string' &&
        (user.role === 'FAN' || user.role === 'ADMIN')
    )
}

export function loadSession(): AuthResponse | null {
    try {
        const stored = sessionStorage.getItem(SESSION_KEY)

        if (!stored) {
            return null
        }

        const session: unknown = JSON.parse(stored)

        if (
            !isAuthResponse(session) ||
            isTokenExpired(session.token)
        ) {
            clearSession()
            return null
        }

        return session
    } catch {
        clearSession()
        return null
    }
}

export function saveSession(session: AuthResponse): void {
    try {
        sessionStorage.setItem(
            SESSION_KEY,
            JSON.stringify(session),
        )
    } catch {
        return
    }
}

export function clearSession(): void {
    try {
        sessionStorage.removeItem(SESSION_KEY)
    } catch {
        return
    }
}
