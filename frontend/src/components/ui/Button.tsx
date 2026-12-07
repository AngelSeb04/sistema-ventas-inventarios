import type { ComponentProps } from 'react'
import { Spinner } from './Feedback'

type ButtonProps = ComponentProps<'button'> & {
  busy?: boolean
  variant?: 'primary' | 'secondary'
}

export function Button({
  busy = false, variant = 'primary', className = '', disabled, type = 'button', children, ...props
}: ButtonProps) {
  return (
    <button
      {...props}
      type={type}
      disabled={disabled || busy}
      aria-busy={busy || undefined}
      className={`button button-${variant} ${className}`}
    >
      {busy && <Spinner />}
      {children}
    </button>
  )
}
