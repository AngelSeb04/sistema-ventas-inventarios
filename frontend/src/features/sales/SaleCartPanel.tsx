import { Minus, Plus, ShoppingCart, Trash2 } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { formatPen, formatPenCents, toCents } from '../../lib/money'
import { quantityError, readQuantity } from './sale-cart'
import type { CartLine } from './sale-cart'

export function SaleCartPanel({ lines, total, units, update, remove, empty, review, blocked, syncing, notice, retrySync, maxExceeded }: {
  lines: CartLine[]
  total: bigint | undefined
  units: number
  update: (id: number, quantity: string) => void
  remove: (id: number) => void
  empty: () => void
  review: () => void
  blocked: boolean
  syncing: boolean
  notice?: string
  retrySync?: () => void
  maxExceeded: boolean
}) {
  const disabled = blocked || syncing

  return (
    <section id="carrito" tabIndex={-1} aria-label="Carrito de venta"
      className="sale-panel flex min-w-0 scroll-mt-4 flex-col rounded-2xl border border-slate-200 bg-white shadow-sm">
      <header className="flex shrink-0 items-center justify-between gap-2 border-b border-slate-100 px-4 py-3">
        <h2 className="flex min-w-0 items-center gap-2 text-lg font-semibold text-ink"><ShoppingCart size={18} aria-hidden="true" /> Carrito</h2>
        {lines.length > 0 &&
          <button type="button" onClick={empty} disabled={disabled}
            className="min-h-8 cursor-pointer rounded text-sm font-semibold text-slate-600 hover:text-ink hover:underline disabled:opacity-60">Vaciar carrito</button>}
      </header>
      <div className="sale-panel-body"
        role="region" aria-label="Productos del carrito" tabIndex={0}>
        {(syncing || notice) && <div className="grid gap-2 px-4 pt-3">
          {syncing && <LoadingStatus label="Actualizando disponibilidad y precios…" />}
          {notice && <Feedback message={notice} />}
          {retrySync && <Button variant="secondary" className="w-fit" onClick={retrySync}>Actualizar disponibilidad</Button>}
        </div>}
        {lines.length === 0 ?
          <p className="px-4 py-5 text-sm text-slate-600">Agrega productos del catálogo para empezar.</p>
          : <ul className="divide-y divide-slate-100">
            {lines.map(line => {
              const { product } = line
              const quantity = readQuantity(line.quantity)
              const error = quantityError(line)
              const field = `sale-quantity-${product.id}`
              const subtotal = error || quantity === undefined ? undefined : toCents(product.unitPrice) * BigInt(quantity)

              return <li key={product.id} className="grid min-w-0 gap-1.5 px-4 py-2">
                <div className="flex min-w-0 items-start justify-between gap-3">
                  <div className="min-w-0">
                    <p className="text-sm leading-snug font-semibold wrap-anywhere text-ink">{product.name}</p>
                    <p className="mt-0.5 text-xs wrap-anywhere text-slate-600">{formatPen(product.unitPrice)} por unidad</p>
                  </div>
                  <button type="button" onClick={() => remove(product.id)} disabled={disabled}
                    aria-label={`Quitar ${product.name}`} title="Quitar producto"
                    className="grid size-9 shrink-0 cursor-pointer place-items-center rounded-lg text-slate-600 hover:bg-rose-50 hover:text-rose-800 disabled:opacity-50">
                    <Trash2 size={17} aria-hidden="true" />
                  </button>
                </div>
                <div className="flex min-w-0 flex-wrap items-center justify-between gap-2">
                  <div className="inline-flex h-10 items-center rounded-lg border border-slate-300">
                    <button type="button" disabled={disabled || quantity === undefined || quantity <= 1}
                      onClick={() => { if (quantity !== undefined) update(product.id, String(quantity - 1)) }}
                      aria-label={`Disminuir cantidad de ${product.name}`} title="Disminuir cantidad"
                      className="grid h-full w-9 cursor-pointer place-items-center rounded-l-lg text-ink hover:bg-canvas disabled:cursor-default disabled:opacity-40">
                      <Minus size={15} aria-hidden="true" />
                    </button>
                    <label className="sr-only" htmlFor={field}>Cantidad de {product.name}</label>
                    <input id={field} type="text" inputMode="numeric" value={line.quantity} disabled={disabled}
                      aria-invalid={Boolean(error)} aria-describedby={error ? `${field}-error` : undefined}
                      onChange={event => update(product.id, event.target.value)} maxLength={10}
                      className="h-full w-12 border-x border-slate-200 bg-white px-0.5 text-center text-sm font-medium text-ink tabular-nums
                        aria-invalid:text-rose-800 disabled:bg-canvas" />
                    <button type="button" disabled={disabled || Boolean(error) || quantity === undefined || quantity >= product.stockQuantity}
                      onClick={() => { if (quantity !== undefined) update(product.id, String(quantity + 1)) }}
                      aria-label={`Aumentar cantidad de ${product.name}`} title="Aumentar cantidad"
                      className="grid h-full w-9 cursor-pointer place-items-center rounded-r-lg text-ink hover:bg-canvas disabled:cursor-default disabled:opacity-40">
                      <Plus size={15} aria-hidden="true" />
                    </button>
                  </div>
                  <p className="min-w-0 text-sm font-bold wrap-anywhere text-ink tabular-nums" aria-label={`Subtotal de ${product.name}`}>
                    {subtotal === undefined ? '—' : formatPenCents(subtotal)}
                  </p>
                </div>
                {error && <p id={`${field}-error`} className="text-sm text-rose-800">{error}</p>}
              </li>
            })}
          </ul>}
      </div>
      <div className="grid shrink-0 gap-2 rounded-b-2xl border-t border-slate-200 bg-canvas px-4 py-3">
        <dl className="grid gap-1 text-sm">
          <div className="flex justify-between gap-3"><dt className="text-slate-600">Unidades</dt>
            <dd className="font-semibold text-ink tabular-nums">{total === undefined ? '—' : units}</dd></div>
          <div className="flex flex-wrap items-baseline justify-between gap-2"><dt className="font-semibold text-ink">Total estimado</dt>
            <dd className="min-w-0 text-2xl font-bold wrap-anywhere text-ink tabular-nums">{total === undefined ? '—' : formatPenCents(total)}</dd></div>
        </dl>
        {maxExceeded && <p className="text-sm text-rose-800">El importe estimado supera el máximo permitido para una venta.</p>}
        <Button onClick={review} disabled={disabled || lines.length === 0 || total === undefined || maxExceeded}>Revisar venta</Button>
      </div>
    </section>
  )
}
