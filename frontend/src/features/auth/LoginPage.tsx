import { useRef, useState } from 'react'
import type { FormEvent } from 'react'
import { ArrowRight, Eye, EyeOff, LockKeyhole, ShieldCheck, UserRound } from 'lucide-react'
import { ApiError } from '../../api/client'
import { Button } from '../../components/ui/Button'
import { Feedback } from '../../components/ui/Feedback'
import { TextField } from '../../components/ui/TextField'
import { AuthLayout } from '../../layouts/AuthLayout'
import { useAuth } from './auth-context'
import type { SessionEndReason } from './auth-context'

type FieldErrors = Partial<Record<'username' | 'password', string>>

export function LoginPage({ reason }: { reason?: SessionEndReason }) {
  const { signIn } = useAuth()
  const usernameRef = useRef<HTMLInputElement>(null)
  const passwordRef = useRef<HTMLInputElement>(null)
  const submitting = useRef(false)
  const [busy, setBusy] = useState(false)
  const [showPassword, setShowPassword] = useState(false)
  const [fieldErrors, setFieldErrors] = useState<FieldErrors>({})
  const [message, setMessage] = useState<string>()
  const [attempted, setAttempted] = useState(false)

  async function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (submitting.current) return

    setAttempted(true)
    setMessage(undefined)
    const form = new FormData(event.currentTarget)
    const username = String(form.get('username') ?? '').trim()
    const password = String(form.get('password') ?? '')
    const errors: FieldErrors = {}
    if (!username) errors.username = 'Escribe tu usuario.'
    else if (username.length > 60) errors.username = 'El usuario debe tener como máximo 60 caracteres.'
    if (!password) errors.password = 'Escribe tu contraseña.'
    setFieldErrors(errors)

    if (errors.username || errors.password) {
      (errors.username ? usernameRef : passwordRef).current?.focus()
      return
    }

    submitting.current = true
    setBusy(true)
    try {
      await signIn({ username, password })
    } catch (error) {
      if (error instanceof ApiError) {
        setMessage(error.message)
        if (error.kind === 'validation') setFieldErrors(error.fieldErrors)
        if (error.kind === 'credentials' && passwordRef.current) {
          passwordRef.current.value = ''
          passwordRef.current.focus()
        }
      } else {
        setMessage('No se pudo iniciar sesión. Inténtalo de nuevo.')
      }
    } finally {
      submitting.current = false
      setBusy(false)
    }
  }

  return (
    <AuthLayout>
      <section aria-labelledby="login-title">
        <h1 id="login-title" className="text-4xl font-bold leading-tight tracking-[-0.045em] text-ink sm:text-[2.65rem]">
          Inicia sesión
        </h1>
        <p className="mt-3 text-[0.96rem] leading-relaxed text-slate-600">
          Accede al sistema de gestión de ventas e inventarios con tu cuenta.
        </p>

        <form className="mt-8 grid gap-5" noValidate onSubmit={submit}>
          {message && <Feedback message={message} />}
          {!attempted && reason === 'expired' && <Feedback message="Tu sesión terminó. Vuelve a iniciar sesión." />}
          {!attempted && reason === 'account-changed' && <Feedback message="Tu cuenta cambió. Vuelve a iniciar sesión." />}
          {!attempted && reason === 'closed' && <Feedback tone="success" message="Cerraste sesión correctamente." />}
          <TextField
            id="username" name="username" label="Usuario" icon={UserRound} ref={usernameRef}
            autoComplete="username" autoCapitalize="none" spellCheck={false} placeholder="Tu nombre de usuario"
            required readOnly={busy} error={fieldErrors.username}
            onChange={() => setFieldErrors(previous => ({ ...previous, username: undefined }))}
          />
          <TextField
            id="password" name="password" label="Contraseña" icon={LockKeyhole} ref={passwordRef}
            autoComplete="current-password" placeholder="Tu contraseña" required readOnly={busy}
            type={showPassword ? 'text' : 'password'} error={fieldErrors.password}
            onChange={() => setFieldErrors(previous => ({ ...previous, password: undefined }))}
            trailing={
              <button
                type="button" className="field-action"
                aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
                aria-controls="password" onClick={() => setShowPassword(previous => !previous)}
              >
                {showPassword ? <EyeOff size={18} aria-hidden="true" /> : <Eye size={18} aria-hidden="true" />}
              </button>
            }
          />
          <Button className="mt-1 w-full" type="submit" busy={busy}>
            {busy ? 'Iniciando sesión…' : 'Iniciar sesión'}
            {!busy && <ArrowRight size={17} aria-hidden="true" />}
          </Button>
        </form>
        <p className="mt-7 flex items-center justify-center gap-2 text-xs font-medium text-slate-600">
          <ShieldCheck size={15} className="text-teal-700" aria-hidden="true" />
          Acceso para usuarios autorizados
        </p>
      </section>
    </AuthLayout>
  )
}
