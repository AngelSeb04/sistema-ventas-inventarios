import { useState } from 'react'
import { ArrowDownToLine, Search, SlidersHorizontal } from 'lucide-react'
import { Link } from 'react-router'
import { useApiQuery } from '../../api/useApiQuery'
import { inventoryPath } from '../../app/modules'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { SelectField } from '../../components/ui/SelectField'
import { StatusLabel } from '../../components/ui/StatusLabel'
import { TextField } from '../../components/ui/TextField'
import { CategoryPicker } from '../catalog/CategoryPicker'
import type { Page, Product } from '../catalog/catalog-api'
import { PagedResults } from '../../components/ui/PagedResults'
import { MovementForm } from './MovementForm'
import { SortSelect } from '../../components/ui/SortSelect'
import { stockPath } from './inventory-api'
import type { Movement, Operation } from './inventory-api'
import { pageSize, readId, readSort, useInventoryFilters } from './inventory-filters'

const sortFields = { id: 'Registro', name: 'Nombre', sku: 'SKU', stockQuantity: 'Existencias', minimumStock: 'Stock mínimo', active: 'Estado' }
const headings = ['Producto / SKU', 'Categoría', 'Stock actual', 'Stock mínimo', 'Disponibilidad', 'Estado', 'Acciones']

interface StockAction {
  operation: Operation
  product?: Product
}

function Availability({ product }: { product: Product }) {
  const available = product.active && product.category.active
  const style = !available ? 'bg-slate-100 text-slate-700' : product.stockQuantity === 0 ? 'bg-rose-50 text-rose-800'
    : product.lowStock ? 'bg-amber-50 text-amber-800' : 'bg-teal-50 text-teal-800'
  const label = !available ? 'No disponible' : product.stockQuantity === 0 ? 'Agotado'
    : product.lowStock ? 'Stock bajo' : 'Disponible'
  return <span className={`inline-flex rounded-md px-2 py-1 text-xs font-medium whitespace-nowrap ${style}`}>{label}</span>
}

function StockTable({ items, open }: { items: Product[]; open: (action: StockAction) => void }) {
  return (
    <div role="region" aria-label="Existencias de productos" tabIndex={0}
      className="overflow-x-auto focus-visible:outline-offset-[-3px]">
      <table className="w-full min-w-[49rem] text-left text-sm">
        <caption className="sr-only">Tabla de existencias</caption>
        <thead className="border-y border-slate-200 bg-canvas text-xs text-slate-600">
          <tr>{headings.map(heading => <th key={heading} scope="col"
            className="px-3 py-3 font-semibold whitespace-nowrap first:pl-4 last:pr-4 last:text-right">{heading}</th>)}</tr>
        </thead>
        <tbody className="divide-y divide-slate-100 text-slate-700">
          {items.map(product => (
            <tr key={product.id} className="hover:bg-canvas/70">
              <th scope="row" className="min-w-40 max-w-64 py-3 pr-3 pl-4">
                <span className="block font-semibold wrap-anywhere text-ink">{product.name}</span>
                <span className="mt-0.5 block text-xs font-normal wrap-anywhere text-slate-600">{product.sku}</span>
              </th>
              <td className="min-w-32 max-w-44 px-3 py-3 wrap-anywhere">{product.category.name}</td>
              <td className="px-3 py-3 font-semibold text-ink tabular-nums">{product.stockQuantity}</td>
              <td className="px-3 py-3 tabular-nums">{product.minimumStock}</td>
              <td className="px-3 py-3"><Availability product={product} /></td>
              <td className="px-3 py-3"><StatusLabel active={product.active} /></td>
              <td className="py-3 pr-4 pl-3">
                <div className="flex justify-end gap-1 whitespace-nowrap">
                  {product.active && product.category.active && (
                    <button type="button" onClick={() => open({ operation: 'entry', product })}
                      aria-label={`Registrar entrada de ${product.name}`}
                      className="inline-flex min-h-10 cursor-pointer items-center gap-1.5 rounded-lg px-2 text-sm font-medium text-teal-800 hover:bg-teal-50">
                      <ArrowDownToLine size={16} aria-hidden="true" /> Entrada
                    </button>
                  )}
                  <button type="button" onClick={() => open({ operation: 'adjustment', product })}
                    aria-label={`Registrar ajuste de ${product.name}`}
                    className="inline-flex min-h-10 cursor-pointer items-center gap-1.5 rounded-lg px-2 text-sm font-medium text-slate-700 hover:bg-slate-100">
                    <SlidersHorizontal size={16} aria-hidden="true" /> Ajuste
                  </button>
                </div>
              </td>
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}

export function StockList() {
  const { params, page, change, changePage } = useInventoryFilters()
  const [action, setAction] = useState<StockAction>()
  const [latest, setLatest] = useState<Movement>()
  const search = (params.get('search') ?? '').slice(0, 150)
  const filter = params.get('active')
  const active = filter === 'true' || filter === 'false' ? filter : ''
  const category = readId(params.get('categoryId'))
  const lowStock = params.get('lowStock') === 'true'
  const sort = readSort(params.get('sort'), sortFields, 'id,asc')
  const query = new URLSearchParams({ page: String(page), size: String(pageSize), sort })
  if (search.trim()) query.set('search', search.trim())
  if (active) query.set('active', active)
  if (category) query.set('categoryId', String(category))
  if (lowStock) query.set('lowStock', 'true')
  const { result, refresh } = useApiQuery<Page<Product>>(`${stockPath}?${query}`, 250)
  const { result: balance, refresh: refreshBalance } = useApiQuery<Product>(latest ? `/api/products/${latest.productId}` : null)

  return (
    <section aria-label="Existencias" className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm">
      <div className="grid gap-4 p-4 sm:p-5">
        <div className="flex flex-wrap items-end justify-between gap-3">
          <h2 className="text-lg font-semibold text-ink">Existencias</h2>
          <div className="flex flex-wrap gap-2">
            <Button variant="secondary" onClick={() => setAction({ operation: 'adjustment' })}>
              <SlidersHorizontal size={16} aria-hidden="true" /> Registrar ajuste
            </Button>
            <Button onClick={() => setAction({ operation: 'entry' })}>
              <ArrowDownToLine size={16} aria-hidden="true" /> Registrar entrada
            </Button>
          </div>
        </div>
        {latest && (
          <div className="grid gap-2">
            <Feedback tone="success" message={latest.type === 'ENTRY' ? 'Entrada registrada.' : 'Ajuste registrado.'} />
            <div className="flex flex-wrap items-center gap-x-4 gap-y-2 text-sm text-slate-700">
              {balance.status === 'loading' && <LoadingStatus label="Consultando saldo actualizado…" />}
              {balance.status === 'ready' && <p>Stock confirmado de {balance.data.name}: <strong>{balance.data.stockQuantity}</strong></p>}
              {balance.status === 'error' && <>
                <p>No se pudo consultar el saldo actualizado.</p>
                <Button variant="secondary" onClick={refreshBalance}>Consultar saldo</Button>
              </>}
              <Link className="font-semibold text-teal-800 hover:underline"
                to={`${inventoryPath}?tab=movimientos&productId=${latest.productId}`}>Ver movimientos del producto</Link>
            </div>
          </div>
        )}
        <div className="grid min-w-0 items-start gap-3 sm:grid-cols-2 xl:grid-cols-4">
          <TextField id="inventory-stock-search" label="Buscar por nombre o SKU" type="search" icon={Search}
            maxLength={150} value={search} onChange={event => change('search', event.target.value, true)} />
          <CategoryPicker label="Filtrar por categoría" value={category} activeOnly={false} clearable
            select={selected => change('categoryId', selected ? String(selected.id) : '')} />
          <SelectField label="Estado" value={active} onChange={event => change('active', event.target.value)}>
            <option value="">Todos los estados</option><option value="true">Activos</option><option value="false">Inactivos</option>
          </SelectField>
          <SortSelect fields={sortFields} selected={sort} change={value => change('sort', value)} />
        </div>
        <label className="flex w-fit cursor-pointer items-center gap-2.5 rounded-lg bg-canvas px-3 py-2 text-sm font-medium text-slate-700">
          <input type="checkbox" className="size-4 accent-teal-700" checked={lowStock}
            onChange={event => change('lowStock', event.target.checked ? 'true' : '')} />
          Solo productos con stock bajo
        </label>
      </div>
      <PagedResults label="productos" result={result} refresh={refresh} changePage={changePage}
        render={items => <StockTable items={items} open={setAction} />} />
      {action && <MovementForm operation={action.operation} initialProduct={action.product}
        close={() => setAction(undefined)} saved={movement => {
          setAction(undefined)
          setLatest(movement)
          refresh()
          refreshBalance()
        }} />}
    </section>
  )
}
