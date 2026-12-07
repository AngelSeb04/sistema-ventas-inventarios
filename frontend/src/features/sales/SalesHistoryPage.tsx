import { CalendarDays, Hash } from 'lucide-react'
import { useSearchParams } from 'react-router'
import { useApiQuery } from '../../api/useApiQuery'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { PagedResults } from '../../components/ui/PagedResults'
import { SortSelect } from '../../components/ui/SortSelect'
import { TextField } from '../../components/ui/TextField'
import { formatLimaDateTime, readDateParam } from '../../lib/lima-time'
import { formatPen } from '../../lib/money'
import type { Role } from '../auth/session-api'
import type { Page } from '../catalog/catalog-api'
import { InventoryPicker } from '../inventory/InventoryPicker'
import { SaleRecord } from './SaleSummary'
import type { ConfirmedSale, SaleSummary } from './sales-api'

const size = 10
const sortFields = { id: 'Venta', soldAt: 'Fecha y hora', totalAmount: 'Importe' }
const headings = ['Venta', 'Fecha y hora (Lima)', 'Vendedor', 'Unidades', 'Importe']
const count = new Intl.NumberFormat('es-PE').format

function readSaleId(value: string | null) {
  if (!value || !/^\d{1,19}$/.test(value)) return
  const id = BigInt(value)
  if (id > 0n && id <= 9223372036854775807n) return String(id)
}

function HistoryTable({ sales, open }: { sales: SaleSummary[]; open: (id: number) => void }) {
  return (
    <div role="region" aria-label="Listado de ventas" tabIndex={0} className="overflow-x-auto focus-visible:outline-offset-[-3px]">
      <table className="w-full min-w-[35rem] text-left text-sm">
        <caption className="sr-only">Tabla del historial de ventas</caption>
        <thead className="border-y border-slate-200 bg-canvas text-xs text-slate-600">
          <tr>{headings.map((heading, index) => (
            <th key={heading} scope="col" className={`px-3 py-3 font-semibold whitespace-nowrap first:pl-5 last:pr-5 ${index >= 3 ? 'text-right' : ''}`}>{heading}</th>
          ))}</tr>
        </thead>
        <tbody className="divide-y divide-slate-100 text-slate-700">
          {sales.map(sale => (
            <tr key={sale.id} className="hover:bg-canvas/70">
              <th scope="row" className="py-3 pr-3 pl-5">
                <button type="button" aria-label={`Ver detalle de venta ${sale.id}`} onClick={() => open(sale.id)}
                  className="min-h-8 cursor-pointer rounded font-semibold text-teal-800 tabular-nums hover:underline">#{sale.id}</button>
              </th>
              <td className="px-3 py-3 whitespace-nowrap tabular-nums">
                <time dateTime={sale.soldAt}>{formatLimaDateTime(new Date(sale.soldAt))}</time>
              </td>
              <td className="min-w-28 max-w-48 px-3 py-3 wrap-anywhere">{sale.seller.username}</td>
              <td className="px-3 py-3 text-right tabular-nums">{count(sale.totalUnits)}</td>
              <td className="py-3 pr-5 pl-3 text-right font-semibold whitespace-nowrap text-ink tabular-nums">{formatPen(sale.totalAmount)}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function Detail({ saleId, close }: { saleId: string; close: () => void }) {
  const id = readSaleId(saleId)
  const { result, refresh } = useApiQuery<ConfirmedSale>(id ? `/api/sales/${id}` : null)

  return (
    <Dialog title={id ? `Venta #${id}` : 'Detalle de venta'} close={close} busy={false}>
      {!id ? <Feedback message="El identificador de la venta no es válido." /> :
        result.status === 'loading' ? <LoadingStatus label="Cargando detalle de venta…" /> :
        result.status === 'error' ? (
          <div className="grid gap-3"><Feedback message={result.message} />
            <Button variant="secondary" className="w-fit" onClick={refresh}>Volver a intentar</Button>
          </div>
        ) : <SaleRecord sale={result.data} />}
      <div className="mt-5 flex justify-end border-t border-slate-100 pt-4">
        <Button variant="secondary" onClick={close}>Cerrar</Button>
      </div>
    </Dialog>
  )
}

export function SalesHistoryPage({ role }: { role: Role }) {
  const [params, setParams] = useSearchParams()
  const admin = role === 'ADMIN'
  const rawId = (params.get('id') ?? '').slice(0, 20)
  const id = readSaleId(rawId)
  const invalidId = Boolean(rawId && !id)
  const from = readDateParam(params.get('from'))
  const to = readDateParam(params.get('to'))
  const invalidRange = Boolean(from && to && from > to)
  const sellerId = Number(params.get('sellerId'))
  const seller = admin && Number.isSafeInteger(sellerId) && sellerId > 0 ? sellerId : undefined
  const requestedPage = Number(params.get('page'))
  const page = Number.isInteger(requestedPage) && requestedPage >= 0 && requestedPage <= Math.floor(2147483647 / size) ? requestedPage : 0
  const [field, direction] = (params.get('sort') ?? 'soldAt,desc').split(',')
  const sort = Object.hasOwn(sortFields, field) && (direction === 'asc' || direction === 'desc') ? `${field},${direction}` : 'soldAt,desc'
  const detail = params.get('venta')
  const filters = new URLSearchParams({ page: String(page), size: String(size), sort })
  if (id) filters.set('id', id)
  if (from) filters.set('from', from)
  if (to) filters.set('to', to)
  if (seller) filters.set('sellerId', String(seller))
  const { result, refresh } = useApiQuery<Page<SaleSummary>>(invalidId || invalidRange ? null : `/api/sales?${filters}`, 250)

  function change(key: string, value: string, replace = false) {
    setParams(previous => {
      const next = new URLSearchParams(previous)
      if (key !== 'page' && key !== 'venta') next.delete('page')
      if (value) next.set(key, value)
      else next.delete(key)
      return next
    }, { replace })
  }

  return (
    <div className="grid min-w-0 gap-5">
      <header>
        <h1 className="page-title">Historial de ventas</h1>
        <p className="mt-2 text-sm text-slate-600">
          {admin ? 'Consulta las ventas registradas y el detalle de cada operación.' : 'Consulta tus ventas y el detalle de cada operación.'}
        </p>
      </header>
      <section aria-label={admin ? 'Ventas generales' : 'Mis ventas'} className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm">
        <div className="grid gap-4 p-4 sm:p-5">
          <h2 className="text-lg font-semibold text-ink">{admin ? 'Ventas generales' : 'Mis ventas'}</h2>
          <div className="grid min-w-0 items-start gap-3 sm:grid-cols-2 xl:grid-cols-3">
            <TextField id="sales-history-id" label="Buscar por ID de venta" type="search" inputMode="numeric" icon={Hash}
              value={rawId} maxLength={20} onChange={event => change('id', event.target.value, true)}
              error={invalidId ? 'Ingresa un identificador entero positivo válido.' : undefined} />
            <TextField id="sales-history-from" label="Desde (Lima)" type="date" icon={CalendarDays}
              value={from} onChange={event => change('from', event.target.value)} />
            <TextField id="sales-history-to" label="Hasta (Lima)" type="date" icon={CalendarDays}
              value={to} onChange={event => change('to', event.target.value)}
              error={invalidRange ? 'La fecha final debe ser igual o posterior a la inicial.' : undefined} />
            {admin && <InventoryPicker kind="user" label="Vendedor" allLabel="Todos los vendedores" value={seller} clearable
              select={selected => change('sellerId', selected ? String(selected) : '')} />}
            <SortSelect fields={sortFields} selected={sort} change={value => change('sort', value)} />
          </div>
        </div>
        {!invalidId && !invalidRange && <PagedResults label="ventas" result={result} refresh={refresh}
          changePage={next => change('page', next > 0 ? String(next) : '')}
          render={sales => <HistoryTable sales={sales} open={saleId => change('venta', String(saleId), true)} />} />}
      </section>
      {detail !== null && <Detail key={detail} saleId={detail} close={() => change('venta', '', true)} />}
    </div>
  )
}
