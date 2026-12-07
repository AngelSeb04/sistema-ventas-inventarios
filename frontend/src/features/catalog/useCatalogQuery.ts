import { useEffect, useState } from 'react'
import { ApiError, apiRequest } from '../../api/client'
import { useAuth } from '../auth/auth-context'
import type { CatalogPath } from './catalog-api'

type QueryResult<T> = { status: 'loading' } | { status: 'ready'; data: T } | { status: 'error'; message: string }

export function useCatalogQuery<T>(path: CatalogPath | null, delay = 0) {
  const { revalidateSession } = useAuth()
  const [revision, setRevision] = useState(0)
  const [result, setResult] = useState<{ key: string; value: QueryResult<T> }>()
  const key = `${path}:${revision}`

  useEffect(() => {
    if (!path) return
    const controller = new AbortController()
    const timer = window.setTimeout(() => {
      void apiRequest<T>(path, { signal: controller.signal }).then(data => {
        if (!controller.signal.aborted) setResult({ key, value: { status: 'ready', data } })
      }).catch((error: unknown) => {
        if (controller.signal.aborted) return
        if (error instanceof ApiError && error.kind === 'session') revalidateSession()
        setResult({ key, value: { status: 'error', message: error instanceof ApiError ? error.message : 'No se pudo cargar el recurso.' } })
      })
    }, delay)
    return () => {
      window.clearTimeout(timer)
      controller.abort()
    }
  }, [key, path, delay, revalidateSession])

  return {
    result: result?.key === key ? result.value : { status: 'loading' } as const,
    refresh: () => setRevision(previous => previous + 1),
  }
}
