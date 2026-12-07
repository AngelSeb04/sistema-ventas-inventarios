import { useState } from 'react'
import type { FormEvent } from 'react'
import { ArrowDownLeft, ArrowUpRight, Hash } from 'lucide-react'
import { Link } from 'react-router'
import { useApiQuery } from '../../api/useApiQuery'
import { useApiWrite } from '../../api/useApiWrite'
import { inventoryPath } from '../../app/modules'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import type { Product } from '../catalog/catalog-api'
import { InventoryPicker } from './InventoryPicker'
import { isUncertain, registerAdjustment, registerEntry } from './inventory-api'
import type { AdjustmentDirection, Movement, Operation } from './inventory-api'

const maxStock = 2147483647
const errorFields = { INSUFFICIENT_STOCK: 'quantity', STOCK_OVERFLOW: 'quantity', INACTIVE_PRODUCT: 'productId' }

interface Review {
  product: Product
  quantity: number
  reason: string
  direction: AdjustmentDirection
  estimatedStock: number
}

export function MovementForm({ operation, initialProduct, close, saved }: {
  operation: Operation
  initialProduct?: Product
  close: () => void
  saved: (movement: Movement) => void
}) {
  const entry = operation === 'entry'
  const [productId, setProductId] = useState(initialProduct?.id)
  const [quantity, setQuantity] = useState('')
  const [reason, setReason] = useState('')
  const [direction, setDirection] = useState<AdjustmentDirection>('INCREASE')
  const [review, setReview] = useState<Review>()
  const { result, refresh } = useApiQuery<Product>(productId ? `/api/products/${productId}` : null)
  const write = useApiWrite({
    errorFields,
    describeError: error => isUncertain(error)
      ? 'No se pudo confirmar el resultado. Consulta el historial de movimientos antes de repetir la operación.'
      : undefined,
  })
  const product = result.status === 'ready' ? result.data : undefined
  const amount = /^\d+$/.test(quantity.trim()) ? Number(quantity) : 0
  const validAmount = amount > 0 && amount <= maxStock
  const negative = !entry && direction === 'DECREASE'
  const projected = product && validAmount ? product.stockQuantity + (negative ? -amount : amount) : undefined
  const validBalance = projected !== undefined && projected >= 0 && projected <= maxStock
  const title = entry ? 'Registrar entrada' : 'Registrar ajuste'
  const uncertain = isUncertain(write.failure)

  function prepare(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const invalid: Record<string, string> = {}
    if (!product) invalid.productId = 'Selecciona un producto y verifica sus existencias.'
    else if (entry && (!product.active || !product.category.active)) {
      invalid.productId = 'La entrada requiere un producto y una categoría activos.'
    }
    if (!validAmount) invalid.quantity = 'Ingresa una cantidad entera entre 1 y 2147483647.'
    else if (projected !== undefined && projected < 0) invalid.quantity = 'El ajuste dejaría el stock por debajo de cero.'
    else if (projected !== undefined && projected > maxStock) invalid.quantity = 'El saldo supera la capacidad de stock.'
    const note = reason.trim()
    if (!note || note.length > 250) invalid.reason = 'Escribe un motivo de hasta 250 caracteres.'
    write.setErrors(invalid)
    if (!product || !validBalance || projected === undefined || Object.keys(invalid).length > 0) return

    setReview({ product, quantity: amount, reason: note, direction, estimatedStock: projected })
  }

  function confirm() {
    if (!review || uncertain) return
    const { product: selected, quantity, reason, direction } = review
    const input = { productId: selected.id, quantity, reason }
    void write.submit(() => entry ? registerEntry(input) : registerAdjustment({ ...input, direction }), saved)
  }

  return (
    <Dialog title={title} close={close} busy={write.busy}>
      {write.message && <div className="mb-4"><Feedback message={write.message} /></div>}
      {review ? (
        <div className="grid gap-4">
          <h3 className="text-base font-semibold text-ink">
            {entry ? 'Confirmar entrada' : review.direction === 'DECREASE' ? 'Confirmar ajuste negativo' : 'Confirmar ajuste positivo'}
          </h3>
          <dl className="grid grid-cols-2 gap-4 rounded-xl border border-slate-200 bg-canvas p-4 text-sm">
            <div className="col-span-2 min-w-0"><dt className="text-slate-600">Producto</dt><dd className="font-semibold wrap-anywhere">{review.product.name} · {review.product.sku}</dd></div>
            <div><dt className="text-slate-600">Variación</dt><dd className={`font-semibold tabular-nums ${negative ? 'text-rose-800' : 'text-teal-800'}`}>{negative ? '−' : '+'}{review.quantity}</dd></div>
            <div><dt className="text-slate-600">Stock estimado</dt><dd className="font-semibold tabular-nums">{review.estimatedStock}</dd></div>
            <div className="col-span-2 min-w-0"><dt className="text-slate-600">Motivo</dt><dd className="whitespace-pre-wrap wrap-anywhere">{review.reason}</dd></div>
          </dl>
          <p className="text-sm text-slate-600">El servidor comprobará el saldo vigente al confirmar.</p>
          <div className="flex flex-wrap justify-end gap-2 border-t border-slate-100 pt-4">
            {uncertain ? <>
              <Button variant="secondary" onClick={close}>Cerrar</Button>
              <Link className="button button-primary" onClick={close}
                to={`${inventoryPath}?tab=movimientos&productId=${review.product.id}`}>Consultar historial</Link>
            </> : <>
              <Button variant="secondary" disabled={write.busy} onClick={() => {
                if (write.failure) refresh()
                write.clearFeedback()
                setReview(undefined)
              }}>Volver al formulario</Button>
              <Button busy={write.busy} onClick={confirm}>{write.busy ? 'Registrando…' : 'Confirmar operación'}</Button>
            </>}
          </div>
        </div>
      ) : (
        <form noValidate onSubmit={prepare} className="grid gap-4">
          <InventoryPicker kind="product" value={productId} select={id => { setProductId(id); write.setErrors({}) }}
            selectedLabel={initialProduct && initialProduct.id === productId ? `${initialProduct.name} · ${initialProduct.sku}` : undefined}
            activeOnly={entry} error={write.errors.productId} />
          {productId && result.status === 'loading' && <LoadingStatus label="Consultando stock actual…" />}
          {productId && result.status === 'error' && <div className="grid gap-2">
            <Feedback message={result.message} />
            <Button variant="secondary" className="w-fit" onClick={refresh}>Volver a intentar</Button>
          </div>}
          <div className="grid gap-4 sm:grid-cols-2">
            {!entry && <SelectField label="Tipo de ajuste" value={direction}
              onChange={event => setDirection(event.target.value === 'DECREASE' ? 'DECREASE' : 'INCREASE')}>
              <option value="INCREASE">Positivo · aumentar stock</option>
              <option value="DECREASE">Negativo · reducir stock</option>
            </SelectField>}
            <TextField id="inventory-quantity" label="Cantidad" name="quantity" value={quantity} inputMode="numeric"
              icon={Hash} required error={write.errors.quantity} onChange={event => setQuantity(event.target.value)} />
          </div>
          <label className="grid gap-1.5 text-sm font-semibold text-slate-800" htmlFor="inventory-reason">Motivo</label>
          <textarea id="inventory-reason" name="reason" required maxLength={250} value={reason}
            aria-invalid={Boolean(write.errors.reason)} aria-describedby={write.errors.reason ? 'inventory-reason-error' : undefined}
            onChange={event => setReason(event.target.value)}
            className="-mt-2 min-h-20 w-full resize-y rounded-xl border border-slate-300 bg-white px-3 py-2 text-sm text-ink" />
          {write.errors.reason && <p id="inventory-reason-error" className="-mt-2 text-sm text-rose-800">{write.errors.reason}</p>}
          <dl className={`grid grid-cols-2 gap-3 rounded-xl border p-3 text-sm ${
            negative ? 'border-rose-200 bg-rose-50 text-rose-900' : 'border-teal-100 bg-teal-50 text-teal-900'
          }`}>
            <div><dt>Stock actual</dt><dd className="text-lg font-semibold tabular-nums">{product?.stockQuantity ?? '—'}</dd></div>
            <div>
              <dt className="flex flex-wrap items-center gap-1">
                {negative ? <ArrowDownLeft size={15} aria-hidden="true" /> : <ArrowUpRight size={15} aria-hidden="true" />} Stock estimado
              </dt>
              <dd className="text-lg font-semibold tabular-nums" aria-live="polite">
                {validBalance ? projected : projected === undefined ? '—' : 'No válido'}
              </dd>
            </div>
          </dl>
          <div className="flex flex-wrap justify-end gap-2 border-t border-slate-100 pt-4">
            <Button variant="secondary" onClick={close}>Cancelar</Button>
            <Button type="submit">Revisar operación</Button>
          </div>
        </form>
      )}
    </Dialog>
  )
}
