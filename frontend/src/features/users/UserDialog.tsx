import { useState } from 'react'
import type { FormEvent } from 'react'
import { Eye, EyeOff, LockKeyhole, UserRound } from 'lucide-react'
import { useApiQuery } from '../../api/useApiQuery'
import { useApiWrite } from '../../api/useApiWrite'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { StatusLabel } from '../../components/ui/StatusLabel'
import { TextField } from '../../components/ui/TextField'
import { formatLimaDateTime } from '../../lib/lima-time'
import type { Role } from '../auth/session-api'
import { RoleLabel } from './RoleLabel'
import { createUser, setUserActive, updateUser } from './users-api'
import type { UserAccount } from './users-api'

export type UserAction =
  | { type: 'create' }
  | { type: 'view' | 'edit'; id: number }
  | { type: 'status'; user: UserAccount }

const fields = { USERNAME_TAKEN: 'username', INVALID_USERNAME: 'username', INVALID_PASSWORD: 'password' }
const passwordRule = 'La contraseña requiere al menos 12 caracteres y un máximo de 72 bytes UTF-8.'
type Writer = ReturnType<typeof useApiWrite>
type Saved = (user: UserAccount, message: string) => void

function AccountInfo({ user }: { user: UserAccount }) {
  return (
    <dl className="grid grid-cols-2 gap-4 text-sm">
      <div className="col-span-2 min-w-0">
        <dt className="text-slate-600">Nombre de usuario</dt><dd className="font-semibold wrap-anywhere">{user.username}</dd>
      </div>
      <div><dt className="mb-1 text-slate-600">Rol</dt><dd><RoleLabel role={user.role} /></dd></div>
      <div><dt className="mb-1 text-slate-600">Estado</dt><dd><StatusLabel active={user.active} /></dd></div>
      <div className="col-span-2">
        <dt className="text-slate-600">Creación (Lima)</dt>
        <dd><time dateTime={user.createdAt}>{formatLimaDateTime(new Date(user.createdAt))}</time></dd>
      </div>
    </dl>
  )
}

function AccountForm({ user, self, writer, close, saved }: {
  user?: UserAccount
  self: number
  writer: Writer
  close: () => void
  saved: Saved
}) {
  const [username, setUsername] = useState(user?.username ?? '')
  const [role, setRole] = useState<Role>(user?.role ?? 'VENDEDOR')
  const [showPassword, setShowPassword] = useState(false)
  const [acknowledged, setAcknowledged] = useState(false)
  const { busy, errors } = writer
  const ownAccount = user?.id === self
  const normalized = username.trim().toLowerCase()
  const roleChange = user && role !== user.role
  const ownRename = ownAccount && normalized !== user?.username
  const needsConfirmation = Boolean(roleChange || ownRename)

  function submit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    if (needsConfirmation && !acknowledged) return
    const invalid: Record<string, string> = {}
    if (!normalized || normalized.length > 60 || /\p{Cc}/u.test(normalized)) {
      invalid.username = 'Ingresa un nombre de usuario válido de hasta 60 caracteres.'
    }
    const form = new FormData(event.currentTarget)
    const password = String(form.get('password') ?? '')
    if (!user) {
      if (!password.trim() || [...password].length < 12 || new TextEncoder().encode(password).length > 72) {
        invalid.password = passwordRule
      }
      if (password !== form.get('confirmPassword')) invalid.confirmPassword = 'Las contraseñas deben coincidir.'
    }
    if (Object.keys(invalid).length) {
      writer.setErrors(invalid)
      return
    }
    void writer.submit(() => user ? updateUser(user.id, normalized, role) : createUser(normalized, password, role),
      updated => saved(updated, user ? 'Usuario actualizado.' : 'Usuario registrado.'))
  }

  return (
    <form noValidate onSubmit={submit} className="grid gap-4">
      <TextField id="account-username" name="username" label="Nombre de usuario" icon={UserRound}
        required maxLength={60} autoComplete="username" autoCapitalize="none" spellCheck={false}
        readOnly={busy} value={username} error={errors.username}
        onChange={event => { setUsername(event.target.value); setAcknowledged(false) }} />
      <SelectField label="Rol" value={role} disabled={busy} onChange={event => {
        setRole(event.target.value === 'ADMIN' ? 'ADMIN' : 'VENDEDOR')
        setAcknowledged(false)
      }}>
        <option value="VENDEDOR">VENDEDOR</option>
        <option value="ADMIN">ADMIN</option>
      </SelectField>
      {!user && <>
        <TextField id="account-password" name="password" label="Contraseña" icon={LockKeyhole}
          type={showPassword ? 'text' : 'password'} autoComplete="new-password" required readOnly={busy}
          error={errors.password} aria-describedby="account-password-rule"
          trailing={<button type="button" className="field-action" disabled={busy}
            aria-label={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
            title={showPassword ? 'Ocultar contraseña' : 'Mostrar contraseña'}
            aria-controls="account-password account-confirm-password" onClick={() => setShowPassword(previous => !previous)}>
            {showPassword ? <EyeOff size={18} aria-hidden="true" /> : <Eye size={18} aria-hidden="true" />}
          </button>} />
        <p id="account-password-rule" className="-mt-2 text-sm text-slate-600">{passwordRule}</p>
        <TextField id="account-confirm-password" name="confirmPassword" label="Confirmar contraseña" icon={LockKeyhole}
          type={showPassword ? 'text' : 'password'} autoComplete="new-password" required readOnly={busy}
          error={errors.confirmPassword} />
      </>}
      {needsConfirmation && <label className="flex cursor-pointer items-start gap-2 rounded-xl bg-amber-50 p-3 text-sm text-amber-900">
        <input type="checkbox" className="mt-0.5 size-4 shrink-0 accent-teal-700" checked={acknowledged}
          disabled={busy} onChange={event => setAcknowledged(event.target.checked)} />
        {ownAccount ? 'Confirmo el cambio y el cierre de mi sesión.' : 'Confirmo el cambio de rol y el cierre de las sesiones vigentes de esta cuenta.'}
      </label>}
      <div className="flex flex-wrap justify-end gap-2 border-t border-slate-100 pt-4">
        <Button variant="secondary" disabled={busy} onClick={close}>Cancelar</Button>
        <Button type="submit" busy={busy} disabled={needsConfirmation && !acknowledged}>{busy ? 'Guardando…' : 'Guardar'}</Button>
      </div>
    </form>
  )
}

export function UserDialog({ action, self, close, saved }: {
  action: UserAction
  self: number
  close: () => void
  saved: Saved
}) {
  const writer = useApiWrite({ errorFields: fields })
  const id = 'id' in action ? action.id : undefined
  const { result, refresh } = useApiQuery<UserAccount>(id ? `/api/users/${id}` : null)
  const user = result.status === 'ready' ? result.data : undefined
  const verb = action.type === 'status' && action.user.active ? 'Desactivar' : 'Activar'
  const title = action.type === 'create' ? 'Registrar usuario' : action.type === 'edit' ? 'Editar usuario'
    : action.type === 'view' ? 'Detalle de usuario' : `${verb} usuario`

  return (
    <Dialog title={title} close={close} busy={writer.busy}>
      {writer.message && <div className="mb-4"><Feedback message={writer.message} /></div>}
      {action.type === 'status' ? (
        <div className="grid gap-3 text-sm text-slate-700">
          <p className="wrap-anywhere">¿Deseas {verb.toLowerCase()} a «{action.user.username}»?</p>
          {action.user.active && <p>Al desactivar la cuenta, se cierran sus sesiones vigentes.</p>}
          <div className="mt-2 flex flex-wrap justify-end gap-2">
            <Button variant="secondary" disabled={writer.busy} onClick={close}>Cancelar</Button>
            <Button busy={writer.busy} onClick={() => {
              const active = !action.user.active
              void writer.submit(() => setUserActive(action.user.id, active),
                updated => saved(updated, active ? 'Usuario activado.' : 'Usuario desactivado.'))
            }}>{verb}</Button>
          </div>
        </div>
      ) : action.type === 'create' || user ? (
        action.type === 'view' && user ? <AccountInfo user={user} /> :
          <AccountForm user={user} self={self} writer={writer} close={close} saved={saved} />
      ) : result.status === 'error' ? (
        <div className="grid gap-3"><Feedback message={result.message} /><Button variant="secondary" onClick={refresh}>Volver a intentar</Button></div>
      ) : <LoadingStatus label="Cargando usuario…" />}
    </Dialog>
  )
}
