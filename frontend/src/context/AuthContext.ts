
import { createContext } from 'react'

import type {
    User,
    LoginRequest,
    SignupRequest,
} from '../types/auth'

export interface AuthContextValue {
    user: User | null
    token: string | null
    isAuthenticated: boolean
    isAdmin: boolean
    login: (request: LoginRequest) => Promise<void>
    signup: (request: SignupRequest) => Promise<void>
    logout: () => void
}

export const AuthContext =
    createContext<AuthContextValue | undefined>(undefined)
