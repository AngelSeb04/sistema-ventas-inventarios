import { useEffect, useState } from 'react'
import { ArrowRight, Boxes, CircleAlert, ClipboardList, PackageSearch, ReceiptText, ShoppingCart, Wallet } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import { Link } from 'react-router'
import { ApiError } from '../../api/client'
import { modules, newSalePath, productsPath, salesHistoryPath } from '../../app/modules'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { useAuth } from '../auth/auth-context'
import type { Role } from '../auth/session-api'
import { getDashboard } from './dashboard-api'
import type { DashboardSummary } from './dashboard-api'
import { formatBusinessDate, formatCount, formatPen } from './format'
import { RecentSales } from './RecentSales'
import { SalesTrend } from './SalesTrend'

type DashboardData = Awaited<ReturnType<typeof getDashboard>>
type DashboardState =
  | { status: 'loading' }
  | { status: 'error'; message: string }
  | { status: 'ready'; data: DashboardData }

const shortcuts = [
  { path: newSalePath, label: 'Nueva venta', icon: ShoppingCart, primary: true },
  { path: salesHistoryPath, label: 'Historial de ventas', icon: ClipboardList },
  { path: productsPath, search: '?lowStock=true', label: 'Productos con stock bajo', icon: PackageSearch },
]

function Indicators({ summary }: { summary: DashboardSummary }) {
  const metrics: { title: string; value: string; icon: LucideIcon; tone: string }[] = [
    { title: 'Importe de ventas del día', value: formatPen(summary.totalAmount), icon: Wallet, tone: 'bg-teal-50 text-teal-800' },
    { title: 'Ventas del día', value: formatCount(summary.saleCount), icon: ReceiptText, tone: 'bg-blue-50 text-blue-800' },
    { title: 'Productos activos', value: formatCount(summary.activeProducts), icon: Boxes, tone: 'bg-slate-100 text-slate-700' },
    { title: 'Productos activos con stock bajo', value: formatCount(summary.lowStockProducts), icon: CircleAlert, tone: 'bg-amber-50 text-amber-800' },
  ]

  return (
    <section aria-label="Indicadores del día">
      <dl className="grid grid-cols-1 gap-3 min-[360px]:grid-cols-2 lg:grid-cols-4">
        {metrics.map(({ title, value, icon: Icon, tone }) => (
          <div key={title} className="min-w-0 rounded-2xl border border-slate-200 bg-white px-3.5 py-3 shadow-sm">
            <span className={`mb-2 grid size-8 place-items-center rounded-[0.65rem] ${tone}`}>
              <Icon size={18} strokeWidth={1.8} aria-hidden="true" />
            </span>
            <dt className="text-sm font-medium leading-snug text-slate-600">{title}</dt>
            <dd className="mt-1.5 text-2xl leading-tight font-bold tracking-tight break-words text-ink tabular-nums">{value}</dd>
          </div>
        ))}
      </dl>
    </section>
  )
}

export function DashboardPage({ role }: { role: Role }) {
  const { revalidateSession } = useAuth()
  const [state, setState] = useState<DashboardState>({ status: 'loading' })
  const [attempt, setAttempt] = useState(0)
  const ownSales = role === 'VENDEDOR'

  useEffect(() => {
    const controller = new AbortController()
    // Let StrictMode dispose of its probe effect before starting HTTP requests.
    queueMicrotask(() => {
      if (controller.signal.aborted) return
      void getDashboard(controller.signal).then(data => {
        if (!controller.signal.aborted) setState({ status: 'ready', data })
      }).catch((error: unknown) => {
        if (controller.signal.aborted) return
        controller.abort()
        if (error instanceof ApiError && error.kind === 'session') revalidateSession()
        setState({ status: 'error', message: error instanceof ApiError ? error.message : 'No se pudo cargar el dashboard.' })
      })
    })
    return () => controller.abort()
  }, [attempt, revalidateSession])

  function retry() {
    setState({ status: 'loading' })
    setAttempt(previous => previous + 1)
  }

  return (
    <div className="grid min-w-0 gap-3">
      <header className="flex flex-wrap items-end justify-between gap-x-6 gap-y-4">
        <div>
          <h1 className="page-title">Dashboard</h1>
          <p className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-sm text-slate-600">
            <span className="font-medium text-slate-700">{ownSales ? 'Mis ventas' : 'Ventas generales'}</span>
            {state.status === 'ready' && <>
              <span aria-hidden="true">·</span>
              <time dateTime={state.data.summary.date}>{formatBusinessDate(state.data.summary.date)}</time>
            </>}
          </p>
        </div>
        <nav className="flex flex-wrap gap-2" aria-label="Accesos directos">
          {shortcuts.filter(shortcut => modules.some(module => module.path === shortcut.path && module.roles.includes(role)))
            .map(({ path, search, label, icon: Icon, primary }) => (
              <Link key={path} to={{ pathname: path, search }} className={`button button-${primary ? 'primary' : 'secondary'}`}>
                <Icon size={16} aria-hidden="true" />
                {label}
              </Link>
            ))}
        </nav>
      </header>

      {state.status === 'loading' && (
        <div className="rounded-2xl border border-slate-200 bg-white px-5 py-7">
          <LoadingStatus label="Cargando indicadores y ventas…" />
        </div>
      )}
      {state.status === 'error' && (
        <div className="rounded-2xl border border-slate-200 bg-white p-5">
          <Feedback message={state.message} />
          <Button type="button" variant="secondary" className="mt-4" onClick={retry}>
            Volver a intentar <ArrowRight size={16} aria-hidden="true" />
          </Button>
        </div>
      )}
      {state.status === 'ready' && <>
        <Indicators summary={state.data.summary} />
        <SalesTrend days={state.data.trend} ownSales={ownSales} />
        <RecentSales sales={state.data.recentSales} ownSales={ownSales} />
      </>}
    </div>
  )
}
