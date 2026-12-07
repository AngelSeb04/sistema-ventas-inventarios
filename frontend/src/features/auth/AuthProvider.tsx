import { useCallback, useEffect, useRef, useState } from 'react'
import type { PropsWithChildren } from 'react'
import { useLocation } from 'react-router'
import { ApiError, clearCsrf, getCsrf } from '../../api/client'
import { AuthContext } from './auth-context'
import type { SessionState } from './auth-context'
import { login, logout, readSession } from './session-api'
import type { LoginCredentials } from './session-api'

export function AuthProvider({ children }: PropsWithChildren) {
  const { pathname } = useLocation()
  const [session, setSession] = useState<SessionState>({ status: 'checking' })
  const revision = useRef(0)
  const changingSession = useRef(false)

  const checkSession = useCallback(async (signal?: AbortSignal) => {
    if (changingSession.current) return

    const request = ++revision.current
    try {
      const identity = await readSession(signal)
      if (!signal?.aborted && request === revision.current) {
        setSession({ status: 'authenticated', identity })
      }
    } catch (error) {
      if (signal?.aborted || request !== revision.current) return
      if (error instanceof ApiError && error.kind === 'session') {
        clearCsrf()
        setSession(previous => {
          if (previous.status === 'anonymous') return previous
          return { status: 'anonymous', reason: previous.status === 'authenticated' ? 'expired' : undefined }
        })
      } else {
        setSession(previous => previous.status === 'checking' || previous.status === 'unavailable'
          ? { status: 'unavailable', message: error instanceof ApiError ? error.message : 'No se pudo comprobar la sesión.' }
          : previous)
      }
    }
  }, [])

  useEffect(() => {
    const controller = new AbortController()
    const check = () => { void checkSession(controller.signal) }
    check()
    window.addEventListener('focus', check)
    return () => {
      controller.abort()
      window.removeEventListener('focus', check)
    }
  }, [checkSession, pathname])

  function retrySession() {
    setSession({ status: 'checking' })
    void checkSession()
  }

  const revalidateSession = useCallback(() => { void checkSession() }, [checkSession])

  function invalidateChangedSession() {
    revision.current++
    clearCsrf()
    setSession({ status: 'anonymous', reason: 'account-changed' })
  }

  async function signIn(credentials: LoginCredentials) {
    if (changingSession.current) return
    changingSession.current = true
    revision.current++
    try {
      setSession({ status: 'authenticated', identity: await login(credentials) })
    } catch (error) {
      if (error instanceof ApiError && error.kind === 'csrf') {
        clearCsrf()
        await getCsrf()
      }
      throw error
    } finally {
      changingSession.current = false
    }
  }

  async function signOut() {
    if (changingSession.current) return
    changingSession.current = true
    revision.current++
    try {
      try {
        await logout()
      } catch (error) {
        if (!(error instanceof ApiError)) throw error
        if (error.kind === 'csrf') {
          clearCsrf()
          const identity = await readSession()
          setSession({ status: 'authenticated', identity })
          await getCsrf()
        }
        throw error
      }
      setSession({ status: 'anonymous', reason: 'closed' })
    } catch (error) {
      if (!(error instanceof ApiError) || error.kind !== 'session') throw error
      clearCsrf()
      setSession({ status: 'anonymous', reason: 'expired' })
    } finally {
      changingSession.current = false
    }
  }

  return <AuthContext value={{ session, signIn, signOut, retrySession, revalidateSession, invalidateChangedSession }}>{children}</AuthContext>
}
