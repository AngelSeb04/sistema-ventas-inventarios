import { CircleAlert, CircleCheck, LoaderCircle } from 'lucide-react'

export function Spinner({ className = '' }: { className?: string }) {
  return <LoaderCircle className={`size-4 motion-safe:animate-spin ${className}`} aria-hidden="true" />
}

export function LoadingStatus({ label }: { label: string }) {
  return <p className="flex items-center gap-2 text-sm font-medium text-slate-600" role="status">
    <Spinner /> {label}
  </p>
}

export function Feedback({ message, tone = 'error' }: { message: string; tone?: 'error' | 'success' }) {
  const isError = tone === 'error'
  const Icon = isError ? CircleAlert : CircleCheck

  return (
    <div
      className={`flex items-start gap-2.5 rounded-xl border px-4 py-3 text-sm leading-relaxed ${
        isError ? 'border-rose-200 bg-rose-50 text-rose-900' : 'border-teal-200 bg-teal-50 text-teal-900'
      }`}
      role={isError ? 'alert' : 'status'}
    >
      <Icon className="mt-0.5 size-4 shrink-0" aria-hidden="true" />
      <p>{message}</p>
    </div>
  )
}
