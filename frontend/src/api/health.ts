export async function checkBackend(signal: AbortSignal): Promise<void> {
  const response = await fetch('/api/health', {
    headers: { Accept: 'application/json' },
    cache: 'no-store',
    signal,
  })

  if (!response.ok) {
    throw new Error('El backend no respondió correctamente.')
  }

  const body: unknown = await response.json()
  if (typeof body !== 'object' || body === null || !('status' in body) || body.status !== 'UP') {
    throw new Error('El backend devolvió un estado inesperado.')
  }
}
