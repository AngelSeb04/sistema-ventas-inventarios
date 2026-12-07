import { useId } from 'react'
import type { ComponentProps } from 'react'

export function SelectField({ label, children, id, ...props }: ComponentProps<'select'> & { label: string }) {
  const generatedId = useId()
  const fieldId = id ?? generatedId

  return (
    <div className="grid min-w-0 gap-1.5 text-sm font-semibold text-slate-800">
      <label htmlFor={fieldId}>{label}</label>
      <select {...props} id={fieldId} className="min-h-11 min-w-0 rounded-xl border border-slate-300 bg-white px-3 py-2 font-normal text-ink">
        {children}
      </select>
    </div>
  )
}
