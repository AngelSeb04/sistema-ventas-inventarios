import { useRef, useState } from 'react'
import { ApiError, clearCsrf, getCsrf } from './client'
import { useAuth } from '../features/auth/auth-context'
import { readSession } from '../features/auth/session-api'

export function useApiWrite({ errorFields = {}, describeError }: {
  errorFields?: Record<string, string>
  describeError?: (error: ApiError) => string | undefined
} = {}) {
  const { revalidateSession } = useAuth()
  const pending = useRef(false)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string>()
  const [failure, setFailure] = useState<ApiError>()
  const [errors, setErrors] = useState<Record<string, string>>({})

  async function submit<T>(operation: () => Promise<T>, done: (data: T) => void, rejected?: (error: unknown) => void) {
    if (pending.current) return
    pending.current = true
    setBusy(true)
    setMessage(undefined)
    setFailure(undefined)
    setErrors({})
    try {
      done(await operation())
    } catch (error) {
      rejected?.(error)
      let failure = error
      if (error instanceof ApiError && error.kind === 'csrf') {
        clearCsrf()
        try {
          await readSession()
          await getCsrf()
        } catch (refreshError) {
          failure = refreshError
        }
      }
      if (failure instanceof ApiError) {
        if (failure.kind === 'session') revalidateSession()
        const field = errorFields[failure.code ?? '']
        setErrors(field ? { ...failure.fieldErrors, [field]: failure.message } : { ...failure.fieldErrors })
        setFailure(failure)
        setMessage(describeError?.(failure) ?? failure.message)
      } else {
        setMessage('No se pudo completar el cambio.')
      }
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  function clearFeedback() {
    setMessage(undefined)
    setFailure(undefined)
    setErrors({})
  }

  return { busy, message, failure, errors, setErrors, submit, clearFeedback }
}
