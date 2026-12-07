import { useEffect, useId, useRef } from 'react'
import type { ReactNode } from 'react'
import { X } from 'lucide-react'

export function Dialog({ title, children, close, busy, footer }: {
  title: string
  children: ReactNode
  close: () => void
  busy: boolean
  footer?: ReactNode
}) {
  const id = useId()
  const element = useRef<HTMLDialogElement>(null)

  useEffect(() => {
    const dialog = element.current
    dialog?.showModal()
    return () => dialog?.close()
  }, [])

  return (
    <dialog ref={element} aria-labelledby={id}
      className={`fixed inset-0 m-auto max-h-[92dvh] w-[calc(100%-1.5rem)] max-w-xl rounded-2xl border border-slate-200 bg-white p-0 text-ink shadow-xl backdrop:bg-ink/55 ${footer ? 'overflow-hidden open:flex open:flex-col' : 'overflow-y-auto'}`}
      onCancel={event => { event.preventDefault(); if (!busy) close() }}>
      <header className="flex shrink-0 items-center justify-between gap-3 border-b border-slate-200 px-5 py-3 sm:px-6">
        <h2 id={id} className="text-lg font-semibold">{title}</h2>
        <button type="button" disabled={busy} onClick={close} aria-label="Cerrar diálogo" title="Cerrar diálogo"
          className="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg text-slate-600 hover:bg-slate-100 disabled:opacity-50">
          <X size={20} aria-hidden="true" />
        </button>
      </header>
      {footer ? <>
        <div className="sale-review-body min-h-0 overflow-y-auto px-4 py-3 sm:px-6"
          role="region" aria-label="Contenido de la revisión" tabIndex={0}>{children}</div>
        <footer className="shrink-0 border-t border-slate-200 px-4 py-3 sm:px-6">{footer}</footer>
      </> : <div className="p-5 sm:p-6">{children}</div>}
    </dialog>
  )
}
