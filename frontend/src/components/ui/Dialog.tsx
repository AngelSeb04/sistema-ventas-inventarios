import { useEffect, useId, useRef } from 'react'
import type { ReactNode } from 'react'
import { X } from 'lucide-react'

export function Dialog({ title, children, close, busy }: {
  title: string
  children: ReactNode
  close: () => void
  busy: boolean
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
      className="fixed inset-0 m-auto max-h-[92dvh] w-[calc(100%-1.5rem)] max-w-xl overflow-y-auto rounded-2xl border border-slate-200 bg-white p-0 text-ink shadow-xl backdrop:bg-ink/55"
      onCancel={event => { event.preventDefault(); if (!busy) close() }}>
      <header className="flex items-center justify-between gap-3 border-b border-slate-200 px-5 py-4 sm:px-6">
        <h2 id={id} className="text-lg font-semibold">{title}</h2>
        <button type="button" disabled={busy} onClick={close} aria-label="Cerrar diálogo"
          className="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg text-slate-600 hover:bg-slate-100 disabled:opacity-50">
          <X size={20} aria-hidden="true" />
        </button>
      </header>
      <div className="p-5 sm:p-6">{children}</div>
    </dialog>
  )
}
