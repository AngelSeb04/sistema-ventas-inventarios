import type { ComponentProps, ReactNode } from 'react'
import type { LucideIcon } from 'lucide-react'

type TextFieldProps = ComponentProps<'input'> & {
  id: string
  label: string
  icon?: LucideIcon
  trailing?: ReactNode
  error?: string
}

export function TextField({ id, label, icon: Icon, trailing, error, 'aria-describedby': description, ...props }: TextFieldProps) {
  const describedBy = [description, error ? `${id}-error` : undefined].filter(Boolean).join(' ')
  return (
    <div className="grid min-w-0 grid-cols-[minmax(0,1fr)] gap-2">
      <label className="text-sm font-semibold text-slate-800" htmlFor={id}>{label}</label>
      <div className={`text-field ${error ? 'text-field-invalid' : ''}`}>
        {Icon && <Icon size={18} className="shrink-0 text-slate-500" aria-hidden="true" />}
        <input {...props} id={id} aria-invalid={Boolean(error)} aria-describedby={describedBy || undefined} />
        {trailing}
      </div>
      {error && <p id={`${id}-error`} className="text-sm text-rose-800">{error}</p>}
    </div>
  )
}
