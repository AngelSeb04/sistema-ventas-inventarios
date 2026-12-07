import { useRef, useState } from 'react'
import { ApiError, clearCsrf, getCsrf } from '../../api/client'
import { useAuth } from '../auth/auth-context'
import { readSession } from '../auth/session-api'

const errorFields: Record<string, string> = {
  SKU_TAKEN: 'sku',
  CATEGORY_NAME_TAKEN: 'name',
  CATEGORY_INACTIVE: 'categoryId',
}

export function useCatalogWrite() {
  const { revalidateSession } = useAuth()
  const pending = useRef(false)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState<string>()
  const [errors, setErrors] = useState<Record<string, string>>({})

  async function submit(operation: () => Promise<unknown>, done: () => void) {
    if (pending.current) return
    pending.current = true
    setBusy(true)
    setMessage(undefined)
    setErrors({})
    try {
      await operation()
      done()
    } catch (error) {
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
        setMessage(failure.message)
      } else {
        setMessage('No se pudo completar el cambio.')
      }
    } finally {
      pending.current = false
      setBusy(false)
    }
  }

  return { busy, message, errors, setErrors, submit }
}
