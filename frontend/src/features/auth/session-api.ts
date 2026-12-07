import { apiRequest, clearCsrf, getCsrf } from '../../api/client'

export type Role = 'ADMIN' | 'VENDEDOR'

export interface SessionIdentity {
  id: number
  username: string
  role: Role
}

export interface LoginCredentials {
  username: string
  password: string
}

interface LogoutResponse {
  status: 'LOGGED_OUT'
}

export function readSession(signal?: AbortSignal): Promise<SessionIdentity> {
  return apiRequest<SessionIdentity>('/api/auth/me', { signal })
}

export async function login({ username, password }: LoginCredentials): Promise<SessionIdentity> {
  const identity = await apiRequest<SessionIdentity>('/api/auth/login', {
    method: 'POST',
    body: new URLSearchParams({ username, password }),
  })
  clearCsrf()
  // The login is already confirmed. A failed token read can be retried before the next write.
  void getCsrf().catch(() => undefined)
  return identity
}

export async function logout(): Promise<void> {
  await apiRequest<LogoutResponse>('/api/auth/logout', { method: 'POST' })
  clearCsrf()
}
