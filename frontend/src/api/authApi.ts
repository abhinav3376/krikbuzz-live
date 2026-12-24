
import { apiRequest } from './client'

import type {
    AuthResponse,
    SignupRequest,
    LoginRequest,
} from '../types/auth'

export const authApi = {
    signup(request: SignupRequest): Promise<AuthResponse> {
        return apiRequest<AuthResponse>('/auth/signup', {
            method: 'POST',
            body: JSON.stringify(request),
        })
    },

    login(request: LoginRequest): Promise<AuthResponse> {
        return apiRequest<AuthResponse>('/auth/login', {
            method: 'POST',
            body: JSON.stringify(request),
        })
    },
}
