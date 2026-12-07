import { useEffect, useId, useRef, useState } from 'react'
import type { ReactNode } from 'react'
import { MoveHorizontal } from 'lucide-react'

export function ScrollableTable({ label, labelledBy, className = '', children }: {
  label?: string
  labelledBy?: string
  className?: string
  children: ReactNode
}) {
  const viewport = useRef<HTMLDivElement>(null)
  const hint = useId()
  const [overflowing, setOverflowing] = useState(false)

  useEffect(() => {
    const region = viewport.current
    if (!region) return
    const observer = new ResizeObserver(() => setOverflowing(region.scrollWidth > region.clientWidth + 1))
    observer.observe(region)
    const table = region.querySelector('table')
    if (table) observer.observe(table)
    return () => observer.disconnect()
  }, [])

  return (
    <>
      {overflowing && <p id={hint} className="flex items-center gap-2 border-t border-slate-100 px-4 py-1.5 text-xs text-slate-600 sm:px-5">
        <MoveHorizontal size={15} className="shrink-0" aria-hidden="true" /> Desplaza la tabla para ver más columnas.
      </p>}
      <div ref={viewport} role="region" aria-label={label} aria-labelledby={labelledBy}
        aria-describedby={overflowing ? hint : undefined} tabIndex={overflowing ? 0 : undefined}
        className={`overflow-x-auto focus-visible:outline-offset-[-3px] ${className}`}>
        {children}
      </div>
    </>
  )
}
