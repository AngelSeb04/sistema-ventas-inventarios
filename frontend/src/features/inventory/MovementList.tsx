import { useState } from 'react'
import { ArrowDownLeft, ArrowUpRight, CalendarDays, ReceiptText } from 'lucide-react'
import { useApiQuery } from '../../api/useApiQuery'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import { formatLimaDateTime } from '../../lib/lima-time'
import type { Page } from '../catalog/catalog-api'
import { InventoryPicker } from './InventoryPicker'
import { InventoryResults } from './InventoryResults'
import { SortSelect } from './SortSelect'
import { movementsPath } from './inventory-api'
import type { Movement } from './inventory-api'
import { pageSize, readId, readSort, useInventoryFilters } from './inventory-filters'

const sortFields = { occurredAt: 'Fecha y hora', id: 'Registro', type: 'Tipo', quantityDelta: 'Variación' }
const types = { ENTRY: 'Entrada', ADJUSTMENT: 'Ajuste', SALE: 'Salida por venta' }
const headings = ['Movimiento', 'Fecha y hora (Lima)', 'Producto / SKU', 'Tipo', 'Variación', 'Usuario']

function MovementBadge({ item }: { item: Movement }) {
  const negative = item.quantityDelta < 0
  const Icon = item.type === 'SALE' ? ReceiptText : negative ? ArrowDownLeft : ArrowUpRight
  const label = item.type === 'ADJUSTMENT' ? (negative ? 'Ajuste negativo' : 'Ajuste positivo') : types[item.type]
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-lg px-2 py-1 text-xs font-semibold whitespace-nowrap ${
      negative ? 'bg-rose-50 text-rose-800' : 'bg-teal-50 text-teal-800'
    }`}>
      <Icon size={14} aria-hidden="true" /> {label}
    </span>
  )
}

function MovementTime({ instant }: { instant: string }) {
  return <time dateTime={instant}>{formatLimaDateTime(new Date(instant))}</time>
}

function QuantityDelta({ quantity }: { quantity: number }) {
  return <span className={`font-semibold tabular-nums ${quantity < 0 ? 'text-rose-800' : 'text-teal-800'}`}>
    {quantity < 0 ? '−' : '+'}{Math.abs(quantity)}
  </span>
}

function MovementTable({ items, open }: { items: Movement[]; open: (id: number) => void }) {
  return (
    <div role="region" aria-label="Historial de movimientos" tabIndex={0} className="overflow-x-auto focus-visible:outline-offset-[-3px]">
      <table className="w-full min-w-[46rem] text-left text-sm">
        <caption className="sr-only">Tabla de movimientos</caption>
        <thead className="border-y border-slate-200 bg-canvas text-xs text-slate-600">
          <tr>{headings.map(heading => <th key={heading} scope="col"
            className="px-3 py-3 font-semibold whitespace-nowrap first:pl-4 last:pr-4">{heading}</th>)}</tr>
        </thead>
        <tbody className="divide-y divide-slate-100 text-slate-700">
          {items.map(item => (
            <tr key={item.id} className="hover:bg-canvas/70">
              <th scope="row" className="py-3 pr-3 pl-4">
                <button type="button" onClick={() => open(item.id)} aria-label={`Ver detalle del movimiento ${item.id}`}
                  className="min-h-8 cursor-pointer rounded font-semibold text-teal-800 tabular-nums hover:underline">
                  #{item.id}
                </button>
              </th>
              <td className="px-3 py-3 whitespace-nowrap tabular-nums"><MovementTime instant={item.occurredAt} /></td>
              <td className="min-w-40 max-w-64 px-3 py-3">
                <span className="block font-semibold wrap-anywhere text-ink">{item.productName}</span>
                <span className="mt-0.5 block text-xs wrap-anywhere text-slate-600">{item.sku}</span>
              </td>
              <td className="px-3 py-3"><MovementBadge item={item} /></td>
              <td className="px-3 py-3"><QuantityDelta quantity={item.quantityDelta} /></td>
              <td className="max-w-48 py-3 pr-4 pl-3 wrap-anywhere">{item.username}</td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

function Detail({ id, close }: { id: number; close: () => void }) {
  const { result, refresh } = useApiQuery<Movement>(`${movementsPath}/${id}`)
  const item = result.status === 'ready' ? result.data : undefined

  return (
    <Dialog title={`Movimiento #${id}`} close={close} busy={false}>
      {result.status === 'loading' && <LoadingStatus label="Cargando movimiento…" />}
      {result.status === 'error' && <div className="grid gap-3">
        <Feedback message={result.message} />
        <Button variant="secondary" className="w-fit" onClick={refresh}>Volver a intentar</Button>
      </div>}
      {item && <>
        <dl className="grid grid-cols-2 gap-4 text-sm">
          <div className="col-span-2 min-w-0">
            <dt className="text-slate-600">Producto</dt>
            <dd className="font-semibold wrap-anywhere">{item.productName} · {item.sku}</dd>
          </div>
          <div><dt className="mb-1 text-slate-600">Tipo</dt><dd><MovementBadge item={item} /></dd></div>
          <div><dt className="text-slate-600">Variación</dt><dd><QuantityDelta quantity={item.quantityDelta} /></dd></div>
          <div><dt className="text-slate-600">Fecha y hora (Lima)</dt><dd><MovementTime instant={item.occurredAt} /></dd></div>
          <div className="min-w-0"><dt className="text-slate-600">Usuario responsable</dt><dd className="wrap-anywhere">{item.username}</dd></div>
          {item.reason && <div className="col-span-2 min-w-0">
            <dt className="text-slate-600">Motivo</dt><dd className="whitespace-pre-wrap wrap-anywhere">{item.reason}</dd>
          </div>}
          {item.saleItemId !== null && <div className="col-span-2">
            <dt className="text-slate-600">Referencia de venta</dt><dd>Línea de venta #{item.saleItemId}</dd>
          </div>}
        </dl>
        <div className="mt-5 flex justify-end border-t border-slate-100 pt-4"><Button variant="secondary" onClick={close}>Cerrar</Button></div>
      </>}
    </Dialog>
  )
}

function readDate(value: string | null) {
  if (!value || !/^\d{4}-\d{2}-\d{2}$/.test(value)) return ''
  const day = new Date(`${value}T00:00:00Z`)
  return Number.isNaN(day.getTime()) || day.toISOString().slice(0, 10) !== value ? '' : value
}

export function MovementList() {
  const { params, page, change, changePage } = useInventoryFilters()
  const [detail, setDetail] = useState<number>()
  const product = readId(params.get('productId'))
  const user = readId(params.get('userId'))
  const filter = params.get('type')
  const type = filter && Object.hasOwn(types, filter) ? filter : ''
  const from = readDate(params.get('from'))
  const to = readDate(params.get('to'))
  const invalidRange = Boolean(from && to && from > to)
  const sort = readSort(params.get('sort'), sortFields, 'occurredAt,desc')
  const query = new URLSearchParams({ page: String(page), size: String(pageSize), sort })
  if (product) query.set('productId', String(product))
  if (user) query.set('userId', String(user))
  if (type) query.set('type', type)
  if (from) query.set('from', from)
  if (to) query.set('to', to)
  const { result, refresh } = useApiQuery<Page<Movement>>(invalidRange ? null : `${movementsPath}?${query}`, 200)

  return (
    <section aria-label="Movimientos" className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm">
      <div className="grid gap-4 p-4 sm:p-5">
        <h2 className="text-lg font-semibold text-ink">Movimientos</h2>
        <div className="grid min-w-0 items-start gap-3 sm:grid-cols-2 xl:grid-cols-3">
          <InventoryPicker kind="product" value={product} clearable select={id => change('productId', id ? String(id) : '')} />
          <InventoryPicker kind="user" value={user} clearable select={id => change('userId', id ? String(id) : '')} />
          <SelectField label="Tipo" value={type} onChange={event => change('type', event.target.value)}>
            <option value="">Todos los tipos</option>
            {Object.entries(types).map(([value, label]) => <option key={value} value={value}>{label}</option>)}
          </SelectField>
          <TextField id="inventory-from" type="date" label="Desde (Lima)" icon={CalendarDays} value={from}
            onChange={event => change('from', event.target.value)} />
          <TextField id="inventory-to" type="date" label="Hasta (Lima)" icon={CalendarDays} value={to}
            error={invalidRange ? 'La fecha final debe ser igual o posterior a la inicial.' : undefined}
            onChange={event => change('to', event.target.value)} />
          <SortSelect fields={sortFields} selected={sort} change={value => change('sort', value)} />
        </div>
      </div>
      {!invalidRange && <InventoryResults label="movimientos" result={result} refresh={refresh} changePage={changePage}
        render={items => <MovementTable items={items} open={setDetail} />} />}
      {detail && <Detail id={detail} close={() => setDetail(undefined)} />}
    </section>
  )
}
