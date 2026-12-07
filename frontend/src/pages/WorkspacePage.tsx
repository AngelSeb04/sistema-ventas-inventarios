import { ArrowLeft, LockKeyhole, MapPinOff } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { Link } from 'react-router'
import { dashboardPath } from '../app/modules'

export function WorkspacePage({ title, description, icon: Icon }: {
  title: string
  description: string
  icon: LucideIcon
}) {
  return (
    <>
      <h1 className="page-title">{title}</h1>
      <p className="mt-2 text-sm leading-relaxed text-slate-600 sm:text-base">{description}</p>
      <section className="empty-panel mt-7" aria-labelledby="module-status">
        <span className="empty-icon"><Icon size={26} strokeWidth={1.7} aria-hidden="true" /></span>
        <h2 id="module-status" className="mt-5 text-lg font-semibold text-ink">Módulo pendiente</h2>
        <p className="mt-2 text-sm leading-relaxed text-slate-600">Esta pantalla estará disponible en una siguiente etapa.</p>
      </section>
    </>
  )
}

export function WorkspaceNotice({ forbidden = false }: { forbidden?: boolean }) {
  const Icon = forbidden ? LockKeyhole : MapPinOff

  return (
    <section className="empty-panel">
      <span className="empty-icon"><Icon size={26} strokeWidth={1.7} aria-hidden="true" /></span>
      <h1 className="mt-5 text-xl font-semibold text-ink">{forbidden ? 'Acceso restringido' : 'Página no encontrada'}</h1>
      <p className="mt-2 text-sm leading-relaxed text-slate-600">
        {forbidden ? 'Tu rol no tiene permiso para abrir este módulo.' : 'Esta dirección no corresponde a un módulo disponible.'}
      </p>
      <Link to={dashboardPath} className="button button-secondary mt-6">
        <ArrowLeft size={16} aria-hidden="true" /> Volver al dashboard
      </Link>
    </section>
  )
}
