import type { Role } from '../auth/session-api'

export function RoleLabel({ role }: { role: Role }) {
  return <span className={`inline-flex rounded-full px-2.5 py-1 text-xs font-semibold ${
    role === 'ADMIN' ? 'bg-blue-50 text-blue-800' : 'bg-slate-100 text-slate-700'
  }`}>{role}</span>
}
