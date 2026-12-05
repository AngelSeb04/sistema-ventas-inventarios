import { useEffect, useState } from 'react'
import { checkBackend } from '../../api/health'

type ConnectionStatus = 'loading' | 'connected' | 'error'

const messages = {
  loading: { text: 'Comprobando conexión…', style: 'bg-slate-100 text-slate-700' },
  connected: { text: 'Backend conectado', style: 'bg-emerald-100 text-emerald-800' },
  error: { text: 'No se pudo conectar con el backend', style: 'bg-rose-100 text-rose-800' },
}

export function ConnectionPage() {
  const [status, setStatus] = useState<ConnectionStatus>('loading')
  const [attempt, setAttempt] = useState(0)

  useEffect(() => {
    const request = new AbortController()
    const timeout = window.setTimeout(() => request.abort(), 5000)
    let active = true

    checkBackend(request.signal)
      .then(() => { if (active) setStatus('connected') })
      .catch(() => { if (active) setStatus('error') })
      .finally(() => window.clearTimeout(timeout))

    return () => {
      active = false
      window.clearTimeout(timeout)
      request.abort()
    }
  }, [attempt])

  const message = messages[status]

  return (
    <main className="grid min-h-screen place-items-center bg-slate-100 px-5 py-12 text-slate-900">
      <section className="w-full max-w-xl rounded-2xl border border-slate-200 bg-white p-8 shadow-sm sm:p-12">
        <h1 className="text-3xl font-semibold tracking-tight sm:text-4xl">
          Sistema Web de Gestión de Ventas e Inventarios
        </h1>
        <p className={`mt-8 w-fit rounded-lg px-4 py-2 text-sm font-medium ${message.style}`} role="status">
          {message.text}
        </p>
        {status === 'error' && (
          <button
            className="mt-4 rounded-lg bg-slate-900 px-4 py-2 text-sm font-medium text-white hover:bg-slate-700 focus-visible:outline-2 focus-visible:outline-offset-4"
            onClick={() => {
              setStatus('loading')
              setAttempt((previous) => previous + 1)
            }}
            type="button"
          >
            Volver a intentar
          </button>
        )}
      </section>
    </main>
  )
}
