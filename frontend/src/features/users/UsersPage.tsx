import { useState } from 'react'
import { Pencil, Plus, Power, Search } from 'lucide-react'
import { useSearchParams } from 'react-router'
import { useApiQuery } from '../../api/useApiQuery'
import { Button } from '../../components/ui/Button'
import { Feedback } from '../../components/ui/Feedback'
import { PagedResults } from '../../components/ui/PagedResults'
import { SelectField } from '../../components/ui/SelectField'
import { StatusLabel } from '../../components/ui/StatusLabel'
import { TextField } from '../../components/ui/TextField'
import { ScrollableTable } from '../../components/ui/ScrollableTable'
import { formatLimaDateTime } from '../../lib/lima-time'
import { useAuth } from '../auth/auth-context'
import type { SessionIdentity } from '../auth/session-api'
import type { Page } from '../catalog/catalog-api'
import { RoleLabel } from './RoleLabel'
import { UserDialog } from './UserDialog'
import type { UserAction } from './UserDialog'
import type { UserAccount } from './users-api'

const size = 10
const headings = ['Usuario', 'Rol', 'Estado', 'Creación (Lima)', 'Acciones']

function UserTable({ users, self, open }: { users: UserAccount[]; self: number; open: (action: UserAction) => void }) {
  if (!users.length) return <p className="border-t border-slate-100 px-5 py-7 text-sm text-slate-600">No hay coincidencias en esta página.</p>
  return (
    <ScrollableTable label="Listado de usuarios">
      <table className="module-table w-full min-w-[39rem] text-left text-sm">
        <caption className="sr-only">Tabla de usuarios</caption>
        <thead className="border-y border-slate-200 bg-canvas text-xs text-slate-600">
          <tr>{headings.map(heading => <th key={heading} scope="col"
            className="px-3 font-semibold whitespace-nowrap first:pl-5 last:pr-5 last:text-right">{heading}</th>)}</tr>
        </thead>
        <tbody className="divide-y divide-slate-100 text-slate-700">
          {users.map(user => (
            <tr key={user.id} className="hover:bg-canvas/70">
              <th scope="row" className="min-w-40 max-w-64 pr-3 pl-5">
                <button type="button" aria-label={`Ver detalle de ${user.username}`} onClick={() => open({ type: 'view', id: user.id })}
                  className="min-h-8 cursor-pointer rounded text-left font-semibold wrap-anywhere text-teal-800 hover:underline">{user.username}</button>
                {user.id === self && <span className="block text-xs font-normal text-slate-600">Tu cuenta</span>}
              </th>
              <td className="px-3"><RoleLabel role={user.role} /></td>
              <td className="px-3"><StatusLabel active={user.active} /></td>
              <td className="px-3 whitespace-nowrap tabular-nums">
                <time dateTime={user.createdAt}>{formatLimaDateTime(new Date(user.createdAt))}</time>
              </td>
              <td className="pr-5 pl-3">
                <div className="flex justify-end gap-1">
                  <button type="button" onClick={() => open({ type: 'edit', id: user.id })}
                    aria-label={`Editar ${user.username}`} title="Editar"
                    className="grid size-10 shrink-0 cursor-pointer place-items-center rounded-lg text-teal-800 hover:bg-teal-50">
                    <Pencil size={17} aria-hidden="true" />
                  </button>
                  <button type="button" onClick={() => open({ type: 'status', user })}
                    aria-label={`${user.active ? 'Desactivar' : 'Activar'} ${user.username}`} title={user.active ? 'Desactivar' : 'Activar'}
                    className="grid size-10 shrink-0 cursor-pointer place-items-center rounded-lg text-slate-700 hover:bg-slate-100">
                    <Power size={17} aria-hidden="true" />
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </ScrollableTable>
  )
}

export function UsersPage({ identity }: { identity: SessionIdentity }) {
  const { invalidateChangedSession } = useAuth()
  const [params, setParams] = useSearchParams()
  const [search, setSearch] = useState('')
  const [role, setRole] = useState('')
  const [active, setActive] = useState('')
  const [action, setAction] = useState<UserAction>()
  const [success, setSuccess] = useState<string>()
  const requested = Number(params.get('page'))
  const page = Number.isInteger(requested) && requested >= 0 && requested <= Math.floor(2147483647 / size) ? requested : 0
  const { result, refresh } = useApiQuery<Page<UserAccount>>(`/api/users?page=${page}&size=${size}`)

  function open(next: UserAction) {
    setSuccess(undefined)
    setAction(next)
  }

  function changePage(next: number) {
    setParams(previous => {
      const query = new URLSearchParams(previous)
      if (next) query.set('page', String(next))
      else query.delete('page')
      return query
    })
  }

  function saved(user: UserAccount, message: string) {
    setAction(undefined)
    if (user.id === identity.id && (!user.active || user.role !== identity.role || user.username !== identity.username)) {
      invalidateChangedSession()
      return
    }
    setSuccess(message)
    refresh()
  }

  function visible(users: UserAccount[]) {
    const term = search.trim().toLowerCase()
    return users.filter(user => user.username.toLowerCase().includes(term)
      && (!role || user.role === role) && (!active || String(user.active) === active))
  }

  return (
    <div className="grid min-w-0 gap-3">
      <header>
        <h1 className="page-title">Usuarios</h1>
        <p className="mt-1 text-sm text-slate-600">Consulta las cuentas y administra sus roles y estados de acceso.</p>
      </header>
      <section aria-label="Cuentas de usuario" className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm">
        <div className="module-filters grid gap-2.5 px-4 py-3 sm:px-5">
          <div className="flex flex-wrap items-center justify-between gap-3">
            <h2 className="text-lg font-semibold text-ink">Cuentas de usuario</h2>
            <Button onClick={() => open({ type: 'create' })}><Plus size={17} aria-hidden="true" /> Registrar usuario</Button>
          </div>
          {success && <Feedback tone="success" message={success} />}
          <div className="grid gap-2">
            <div className="grid min-w-0 items-start gap-2.5 sm:grid-cols-2 lg:grid-cols-3">
              <TextField id="users-search" label="Buscar por nombre de usuario" type="search" icon={Search}
                placeholder="Ej. demo.vendedor1" value={search} maxLength={60} onChange={event => setSearch(event.target.value)} aria-describedby="users-search-scope" />
              <SelectField label="Rol" value={role} onChange={event => setRole(event.target.value)}>
                <option value="">Todos los roles</option><option value="ADMIN">ADMIN</option><option value="VENDEDOR">VENDEDOR</option>
              </SelectField>
              <SelectField label="Estado" value={active} onChange={event => setActive(event.target.value)}>
                <option value="">Todos los estados</option><option value="true">Activos</option><option value="false">Inactivos</option>
              </SelectField>
            </div>
            <div className="flex flex-wrap items-center gap-x-3 gap-y-1">
              <p id="users-search-scope" className="text-sm text-slate-600">La búsqueda y los filtros se aplican a la página actual.</p>
              {(search || role || active) && <button type="button"
                className="min-h-8 cursor-pointer rounded text-sm font-semibold text-teal-800 hover:underline"
                onClick={() => { setSearch(''); setRole(''); setActive('') }}>Limpiar filtros</button>}
            </div>
          </div>
        </div>
        <PagedResults label="usuarios" result={result} refresh={refresh} changePage={changePage}
          render={users => <UserTable users={visible(users)} self={identity.id} open={open} />} />
      </section>
      {action && <UserDialog action={action} self={identity.id} close={() => setAction(undefined)} saved={saved} />}
    </div>
  )
}
