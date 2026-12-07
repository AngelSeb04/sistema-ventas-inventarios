import { useEffect, useRef, useState } from 'react'

function hasPendingSale(key: string) {
  try {
    return window.localStorage.getItem(key) === '1'
  } catch {
    return false
  }
}

export function useSaleGuard(userId: number) {
  const key = `ventas-inventarios:pending-sale:${userId}`
  const lock = useRef(false)
  const [blocked, setBlocked] = useState(() => hasPendingSale(key))

  useEffect(() => {
    function sync(event: StorageEvent) {
      if (!lock.current && (event.key === key || event.key === null)) setBlocked(hasPendingSale(key))
    }
    window.addEventListener('storage', sync)
    return () => window.removeEventListener('storage', sync)
  }, [key])

  function begin() {
    if (lock.current || blocked || hasPendingSale(key)) {
      setBlocked(true)
      return false
    }
    lock.current = true
    setBlocked(true)
    try {
      window.localStorage.setItem(key, '1')
    } catch {
      // Keep the in-memory safeguard if storage is unavailable.
    }
    return true
  }

  function clear() {
    lock.current = false
    try {
      window.localStorage.removeItem(key)
    } catch {
      // The in-memory guard is still cleared.
    }
    setBlocked(false)
  }

  return { blocked, begin, clear }
}
