
interface RequestOptions extends RequestInit {
    token?: string
}

export class ApiError extends Error {
    readonly status: number
    readonly details: unknown

    constructor(status: number, message: string, details?: unknown) {
        super(message)
        this.name = 'ApiError'
        this.status = status
        this.details = details
    }
}

const API_BASE = '/api'

function getErrorMessage(status: number): string {
    switch (status) {
        case 400:
            return 'Invalid request. Please check your input.'
        case 401:
            return 'Authentication required or invalid credentials.'
        case 403:
            return 'You do not have permission to perform this action.'
        case 404:
            return 'The requested resource was not found.'
        case 409:
            return 'This action conflicts with the current match state.'
        case 422:
            return 'Your request could not be accepted.'
        case 429:
            return 'Too many requests. Please try again shortly.'
        case 500:
        case 502:
        case 503:
        case 504:
            return 'The server is temporarily unavailable. Please try again.'
        default:
            return `Request failed with status ${status}.`
    }
}

export async function apiRequest<T>(
    path: string,
    options: RequestOptions = {},
): Promise<T> {
    const { token, ...requestOptions } = options

    const headers = new Headers(requestOptions.headers)

    headers.set('Accept', 'application/json')

    if (requestOptions.body != null && !headers.has('Content-Type')) {
        headers.set('Content-Type', 'application/json')
    }

    if (token) {
        headers.set('Authorization', `Bearer ${token}`)
    }

    let response: Response

    try {
        response = await fetch(`${API_BASE}${path}`, {
            ...requestOptions,
            headers,
        })
    } catch (error) {
        if (error instanceof Error && error.name === 'AbortError') {
            throw error
        }

        throw new ApiError(
            0,
            'Unable to connect to the server. Check your connection.',
        )
    }

    if (!response.ok) {
        const details: unknown = await response.json().catch(() => null)

        let message = getErrorMessage(response.status)

        if (
            details !== null &&
            typeof details === 'object' &&
            'message' in details &&
            typeof details.message === 'string' &&
            details.message.trim().length > 0 &&
            response.status < 500
        ) {
            message = details.message
        }

        throw new ApiError(response.status, message, details)
    }

    if (response.status === 204) {
        return undefined as T
    }

    try {
        return (await response.json()) as T
    } catch {
        throw new ApiError(
            response.status,
            'The server returned an invalid response.',
        )
    }
}
