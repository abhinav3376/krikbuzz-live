
export type Role = 'FAN' | 'ADMIN'

export interface User {
    id: number
    name: string
    email: string
    role: Role
}

export interface SignupRequest {
    name: string
    email: string
    password: string
}

export interface LoginRequest {
    email: string
    password: string
}

export interface AuthResponse {
    token: string
    user: User
}
