import { useEffect, useRef, useState } from 'react'

function readMarker(key: string) {
  try {
    return window.localStorage.getItem(key)
  } catch {
    return undefined
  }
}

function saveMarker(key: string, marker: string | null) {
  try {
    if (marker === null) window.localStorage.removeItem(key)
    else window.localStorage.setItem(key, marker)
  } catch {
    // The current tab still retains the marker in memory.
  }
}

export function useSaleGuard(userId: number, discardResolvedCart: () => void) {
  const key = `ventas-inventarios:pending-sale:${userId}`
  const own = useRef<string | null>(null)
  const sending = useRef(false)
  const [marker, setMarker] = useState(() => readMarker(key) ?? null)

  useEffect(() => {
    function sync(event: StorageEvent) {
      if (sending.current || (event.key !== key && event.key !== null)) return
      const latest = readMarker(key)
      if (latest === undefined) return
      if (own.current && latest !== own.current) {
        own.current = null
        discardResolvedCart()
      }
      setMarker(latest)
    }
    window.addEventListener('storage', sync)
    return () => window.removeEventListener('storage', sync)
  }, [key, discardResolvedCart])

  function begin() {
    const latest = readMarker(key)
    if (sending.current || marker || latest) {
      if (latest) setMarker(latest)
      return false
    }
    const attempt = crypto.randomUUID()
    own.current = attempt
    sending.current = true
    saveMarker(key, attempt)
    setMarker(attempt)
    return true
  }

  function settle(definitive: boolean) {
    const attempt = own.current
    const latest = readMarker(key)
    sending.current = false
    if (definitive) {
      own.current = null
      if (latest === attempt) saveMarker(key, null)
      setMarker(latest && latest !== attempt ? latest : null)
    } else if (latest && latest !== attempt) {
      own.current = null
      setMarker(latest)
      discardResolvedCart()
    } else {
      if (latest === null) saveMarker(key, attempt)
      setMarker(attempt)
    }
  }

  function acknowledge(expected: string) {
    const latest = readMarker(key)
    const current = latest === undefined ? marker : latest
    if (sending.current || current !== expected) {
      if (!sending.current) setMarker(current)
      return false
    }
    own.current = null
    saveMarker(key, null)
    setMarker(null)
    return true
  }

  return { blocked: Boolean(marker), marker, begin, settle, acknowledge }
}
