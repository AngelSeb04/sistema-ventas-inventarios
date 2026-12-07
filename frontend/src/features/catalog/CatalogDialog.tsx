import { useState } from 'react'
import type { FormEvent } from 'react'
import { Boxes, Hash, Tag, Wallet } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { TextField } from '../../components/ui/TextField'
import { formatPen } from '../../lib/money'
import { CategoryPicker } from './CategoryPicker'
import type { CatalogKind, Category, Product } from './catalog-api'
import { isProduct, normalizePrice, saveCategory, saveProduct, setCatalogStatus } from './catalog-api'
import { useCatalogQuery } from './useCatalogQuery'
import { useCatalogWrite } from './useCatalogWrite'

export type CatalogAction =
  | { type: 'create' }
  | { type: 'edit' | 'view'; id: number }
  | { type: 'status'; item: Product | Category }

export function StatusLabel({ active }: { active: boolean }) {
  return (
    <span className={`inline-flex items-center gap-1.5 rounded-full px-2.5 py-1 text-xs font-semibold ${
      active ? 'bg-teal-50 text-teal-800' : 'bg-slate-100 text-slate-700'
    }`}>
      <span aria-hidden="true" className="size-1.5 rounded-full bg-current" />
      {active ? 'Activo' : 'Inactivo'}
    </span>
  )
}

function Details({ item }: { item: Product | Category }) {
  const fields = 'sku' in item ? [
    ['SKU', item.sku],
    ['Categoría', item.category.name],
    ['Precio', formatPen(item.unitPrice)],
    ['Existencias', item.stockQuantity],
    ['Stock mínimo', item.minimumStock],
  ] : []

  return (
    <dl className="grid grid-cols-2 gap-4 text-sm">
      <div className="col-span-2 min-w-0"><dt className="text-slate-600">Nombre</dt><dd className="font-semibold wrap-anywhere">{item.name}</dd></div>
      {fields.map(([label, value]) => (
        <div key={label} className="min-w-0"><dt className="text-slate-600">{label}</dt><dd className="font-semibold wrap-anywhere">{value}</dd></div>
      ))}
      <div><dt className="mb-1 text-slate-600">Estado</dt><dd><StatusLabel active={item.active} /></dd></div>
    </dl>
  )
}

type Writer = ReturnType<typeof useCatalogWrite>
type Saved = (message: string) => void

function readText(value: FormDataEntryValue | null): string {
  return String(value ?? '').trim()
}

function validText(value: string, limit: number): boolean {
  return Boolean(value) && value.length <= limit && !/\p{Cc}/u.test(value)
}

function FormActions({ busy, close }: { busy: boolean; close: () => void }) {
  return (
    <div className="flex flex-wrap justify-end gap-2 border-t border-slate-100 pt-4">
      <Button variant="secondary" onClick={close} disabled={busy}>Cancelar</Button>
      <Button type="submit" busy={busy}>{busy ? 'Guardando…' : 'Guardar'}</Button>
    </div>
  )
}

function CategoryForm({ item, writer, close, saved }: {
  item?: Category; writer: Writer; close: () => void; saved: Saved
}) {
  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const name = readText(new FormData(event.currentTarget).get('name'))
    if (!validText(name, 100)) {
      writer.setErrors({ name: 'Escribe un nombre válido de hasta 100 caracteres.' })
      return
    }
    void writer.submit(() => saveCategory(name, item?.id), () => saved(item ? 'Categoría actualizada.' : 'Categoría registrada.'))
  }

  return (
    <form noValidate onSubmit={onSubmit} className="grid gap-4">
      <TextField id="catalog-category-name" name="name" label="Nombre de categoría" icon={Tag} required
        maxLength={100} defaultValue={item?.name} readOnly={writer.busy} error={writer.errors.name} />
      <FormActions busy={writer.busy} close={close} />
    </form>
  )
}

function ProductForm({ item, writer, close, saved }: {
  item?: Product; writer: Writer; close: () => void; saved: Saved
}) {
  const [category, setCategory] = useState(item?.category)
  const activeOnly = item?.active ?? true
  const { busy, errors } = writer

  function onSubmit(event: FormEvent<HTMLFormElement>) {
    event.preventDefault()
    const form = new FormData(event.currentTarget)
    const sku = readText(form.get('sku')).toUpperCase()
    const name = readText(form.get('name'))
    const unitPrice = normalizePrice(readText(form.get('unitPrice')))
    const minimum = readText(form.get('minimumStock'))
    const minimumStock = Number(minimum)
    const invalid: Record<string, string> = {}

    if (!item && !validText(sku, 40)) invalid.sku = 'Escribe un SKU válido de hasta 40 caracteres.'
    if (!validText(name, 150)) invalid.name = 'Escribe un nombre válido de hasta 150 caracteres.'
    if (!category) invalid.categoryId = 'Selecciona una categoría.'
    else if (activeOnly && !category.active) invalid.categoryId = 'El producto activo requiere una categoría activa.'
    if (!unitPrice) invalid.unitPrice = 'Ingresa un importe mayor que cero con hasta 17 enteros y 2 decimales.'
    if (!/^\d+$/.test(minimum) || minimumStock > 2147483647) invalid.minimumStock = 'Ingresa un entero entre 0 y 2147483647.'
    if (Object.keys(invalid).length > 0 || !category || !unitPrice) {
      writer.setErrors(invalid)
      return
    }

    const fields = { name, categoryId: category.id, unitPrice, minimumStock }
    void writer.submit(() => item ? saveProduct(fields, item.id) : saveProduct({ ...fields, sku }),
      () => saved(item ? 'Producto actualizado.' : 'Producto registrado.'))
  }

  return (
    <form noValidate onSubmit={onSubmit} className="grid gap-4">
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField id="catalog-product-name" name="name" label="Nombre" icon={Tag} required maxLength={150}
          defaultValue={item?.name} readOnly={busy} error={errors.name} />
        <TextField id="catalog-product-sku" name="sku" label="SKU" icon={Hash} required={!item} maxLength={40}
          defaultValue={item?.sku} readOnly={busy || Boolean(item)} error={errors.sku} />
      </div>
      <CategoryPicker label="Categoría" value={category?.id} initialCategory={item?.category}
        select={setCategory} activeOnly={activeOnly} disabled={busy} error={errors.categoryId} />
      <div className="grid gap-4 sm:grid-cols-2">
        <TextField id="catalog-price" name="unitPrice" label="Precio (PEN)" icon={Wallet} required inputMode="decimal"
          defaultValue={item?.unitPrice} readOnly={busy} error={errors.unitPrice} />
        <TextField id="catalog-minimum" name="minimumStock" label="Stock mínimo" icon={Boxes} required inputMode="numeric"
          defaultValue={item?.minimumStock ?? 0} readOnly={busy} error={errors.minimumStock} />
      </div>
      <p className="rounded-xl bg-canvas px-3 py-2.5 text-sm text-slate-600">
        <strong className="text-ink">{item ? 'Existencias' : 'Stock inicial'}: {item?.stockQuantity ?? 0}.</strong> El stock se actualiza desde Inventario.
      </p>
      <FormActions busy={busy} close={close} />
    </form>
  )
}

export function CatalogDialog({ kind, action, close, saved }: {
  kind: CatalogKind
  action: CatalogAction
  close: () => void
  saved: Saved
}) {
  const product = kind === 'products'
  const resource = product ? 'producto' : 'categoría'
  const write = useCatalogWrite()
  const id = 'id' in action ? action.id : undefined
  const { result, refresh } = useCatalogQuery<Product | Category>(id === undefined ? null : `/api/${kind}/${id}`)
  const item = result.status === 'ready' ? result.data : undefined
  const title = action.type === 'status'
    ? `${action.item.active ? 'Desactivar' : 'Activar'} ${resource}`
    : `${action.type === 'create' ? 'Registrar' : action.type === 'edit' ? 'Editar' : 'Detalle de'} ${resource}`

  return (
    <Dialog title={title} close={close} busy={write.busy}>
      {write.message && <div className="mb-4"><Feedback message={write.message} /></div>}
      {action.type === 'status' ? (
        <>
          <p className="text-sm leading-relaxed text-slate-700 wrap-anywhere">
            ¿Deseas {action.item.active ? 'desactivar' : 'activar'} «{action.item.name}»?
          </p>
          <div className="mt-5 flex flex-wrap justify-end gap-2">
            <Button variant="secondary" onClick={close} disabled={write.busy}>Cancelar</Button>
            <Button busy={write.busy} onClick={() => {
              const active = !action.item.active
              void write.submit(() => setCatalogStatus(kind, action.item.id, active), () => saved(
                product ? (active ? 'Producto activado.' : 'Producto desactivado.')
                  : (active ? 'Categoría activada.' : 'Categoría desactivada.'),
              ))
            }}>{action.item.active ? 'Desactivar' : 'Activar'}</Button>
          </div>
        </>
      ) : action.type === 'create' || item ? (
        action.type === 'view' && item ? <Details item={item} />
          : product ? <ProductForm item={item && isProduct(item) ? item : undefined} writer={write} close={close} saved={saved} />
            : <CategoryForm item={item} writer={write} close={close} saved={saved} />
      ) : result.status === 'error' ? (
        <div className="grid gap-3"><Feedback message={result.message} /><Button variant="secondary" onClick={refresh}>Volver a intentar</Button></div>
      ) : <LoadingStatus label="Cargando detalle…" />}
    </Dialog>
  )
}
