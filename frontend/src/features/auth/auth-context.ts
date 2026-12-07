import { createContext, useContext } from 'react'
import type { LoginCredentials, SessionIdentity } from './session-api'

export type SessionEndReason = 'expired' | 'closed' | 'account-changed'

export type SessionState =
  | { status: 'checking' }
  | { status: 'unavailable'; message: string }
  | { status: 'anonymous'; reason?: SessionEndReason }
  | { status: 'authenticated'; identity: SessionIdentity }

interface AuthContextValue {
  session: SessionState
  signIn: (credentials: LoginCredentials) => Promise<void>
  signOut: () => Promise<void>
  retrySession: () => void
  revalidateSession: () => void
  invalidateChangedSession: () => void
}

export const AuthContext = createContext<AuthContextValue | null>(null)

export function useAuth(): AuthContextValue {
  const auth = useContext(AuthContext)
  if (!auth) throw new Error('AuthProvider is required')
  return auth
}
