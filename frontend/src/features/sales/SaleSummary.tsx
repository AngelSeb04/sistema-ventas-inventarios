import { CircleCheck, ReceiptText } from 'lucide-react'
import { Link } from 'react-router'
import { salesHistoryPath } from '../../app/modules'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { formatLimaDateTime } from '../../lib/lima-time'
import { formatPen, formatPenCents, toCents } from '../../lib/money'
import type { ConfirmedSale, SaleLineRequest } from './sales-api'

export interface ReviewedLine extends SaleLineRequest {
  name: string
  sku: string
  unitPrice: string
}

export interface SaleReview {
  items: ReviewedLine[]
  total: bigint
}

interface SummaryLine {
  id: number
  name: string
  sku: string
  quantity: number
  unitPrice: string
  subtotal: string
}

function SaleLines({ lines }: { lines: SummaryLine[] }) {
  return (
    <ul className="divide-y divide-slate-100 rounded-xl border border-slate-200 bg-white" aria-label="Productos de la venta">
      {lines.map(line => (
        <li key={line.id} className="grid min-w-0 gap-2 px-4 py-3 sm:grid-cols-[minmax(0,1fr)_auto]">
          <div className="min-w-0">
            <p className="font-semibold wrap-anywhere text-ink">{line.name}</p>
            <p className="mt-0.5 text-xs wrap-anywhere text-slate-600">{line.sku}</p>
          </div>
          <div className="min-w-0 sm:text-right">
            <p className="text-sm font-semibold wrap-anywhere text-ink tabular-nums">{line.subtotal}</p>
            <p className="text-xs wrap-anywhere text-slate-600">{line.quantity} × {line.unitPrice}</p>
          </div>
        </li>
      ))}
    </ul>
  )
}

export function ReviewSale({ sale, busy, blocked, error, back, confirm }: {
  sale: SaleReview
  busy: boolean
  blocked: boolean
  error?: string
  back: () => void
  confirm: () => void
}) {
  const lines = sale.items.map(line => ({
    id: line.productId, name: line.name, sku: line.sku, quantity: line.quantity,
    unitPrice: formatPen(line.unitPrice), subtotal: formatPenCents(toCents(line.unitPrice) * BigInt(line.quantity)),
  }))

  return (
    <Dialog title="Revisar venta" busy={busy} close={back}>
      <div className="grid gap-4">
        {error && <Feedback message={error} />}
        {busy && <LoadingStatus label="Procesando venta…" />}
        <SaleLines lines={lines} />
        <div className="flex flex-wrap items-center justify-between gap-2 rounded-xl bg-canvas px-4 py-3">
          <span className="text-sm font-semibold">Total estimado</span>
          <strong className="text-lg wrap-anywhere text-ink tabular-nums">{formatPenCents(sale.total)}</strong>
        </div>
        <p className="text-sm leading-relaxed text-slate-600">Al confirmar, el servidor comprueba el stock y aplica los precios vigentes.</p>
        <div className="flex flex-wrap justify-end gap-2 border-t border-slate-100 pt-4">
          <Button variant="secondary" disabled={busy} onClick={back}>Volver al carrito</Button>
          {!error && <Button busy={busy} disabled={blocked && !busy} onClick={confirm}>
            {busy ? 'Confirmando…' : 'Confirmar venta'}
          </Button>}
        </div>
      </div>
    </Dialog>
  )
}

export function SaleRecord({ sale, estimated }: {
  sale: ConfirmedSale
  estimated?: SaleReview
}) {
  const revisedPrices = estimated && sale.items.some(item => {
    const original = estimated.items.find(line => line.productId === item.productId)
    return original && toCents(item.unitPrice) !== toCents(original.unitPrice)
  })
  const lines = sale.items.map(line => ({
    id: line.id, name: line.productName, sku: line.sku, quantity: line.quantity,
    unitPrice: formatPen(line.unitPrice), subtotal: formatPen(line.subtotal),
  }))

  return (
    <div className="grid min-w-0 gap-5">
      <dl className="grid gap-3 rounded-xl bg-canvas p-4 text-sm sm:grid-cols-2">
        <div><dt className="text-slate-600">Fecha y hora (Lima)</dt>
          <dd className="mt-1 font-semibold text-ink"><time dateTime={sale.soldAt}>{formatLimaDateTime(new Date(sale.soldAt))}</time></dd></div>
        <div className="min-w-0"><dt className="text-slate-600">Vendedor</dt>
          <dd className="mt-1 font-semibold wrap-anywhere text-ink">{sale.seller.username}</dd></div>
      </dl>
      {revisedPrices && estimated && <div role="status" className="rounded-xl border border-amber-200 bg-amber-50 p-3 text-sm leading-relaxed text-amber-900">
        Los precios vigentes cambiaron al confirmar. Estimado: {formatPenCents(estimated.total)}. Importe confirmado: {formatPen(sale.totalAmount)}.
      </div>}
      <SaleLines lines={lines} />
      <div className="flex flex-wrap items-baseline justify-between gap-2 border-t border-slate-200 pt-4">
        <span className="font-semibold text-ink">Total confirmado</span>
        <strong className="text-2xl wrap-anywhere text-ink tabular-nums">{formatPen(sale.totalAmount)}</strong>
      </div>
    </div>
  )
}

export function SaleReceipt({ sale, estimated, again }: {
  sale: ConfirmedSale
  estimated: SaleReview
  again: () => void
}) {
  return (
    <section aria-labelledby="sale-confirmed-title" className="mx-auto grid w-full max-w-3xl min-w-0 gap-5 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:p-6">
      <header className="flex items-start gap-3">
        <span className="grid size-11 shrink-0 place-items-center rounded-xl bg-teal-50 text-teal-800">
          <CircleCheck size={23} aria-hidden="true" />
        </span>
        <div>
          <h2 id="sale-confirmed-title" className="text-xl font-semibold text-ink">Venta registrada</h2>
          <p className="mt-1 text-sm text-slate-600">Venta #{sale.id}</p>
        </div>
      </header>
      <SaleRecord sale={sale} estimated={estimated} />
      <div className="flex flex-wrap justify-end gap-2">
        <Link to={salesHistoryPath} className="button button-secondary">Ver historial</Link>
        <Link to={`${salesHistoryPath}?venta=${sale.id}`} className="button button-secondary">Ver detalle</Link>
        <Button onClick={again}><ReceiptText size={17} aria-hidden="true" /> Comenzar nueva venta</Button>
      </div>
    </section>
  )
}
