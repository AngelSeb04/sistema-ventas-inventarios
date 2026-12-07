import { PackageSearch, Plus } from 'lucide-react'
import type { QueryResult } from '../../api/useApiQuery'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { Pagination } from '../../components/ui/Pagination'
import { TextField } from '../../components/ui/TextField'
import { formatPen } from '../../lib/money'
import { CategoryPicker } from '../catalog/CategoryPicker'
import type { Category, Page, Product } from '../catalog/catalog-api'
import { canSell, readQuantity } from './sale-cart'
import type { CartLine } from './sale-cart'

export function SaleCatalog({ result, retry, page, changePage, category, selectCategory, search, setSearch, lines, add, disabled }: {
  result: QueryResult<Page<Product>>
  retry: () => void
  page: number
  changePage: (page: number) => void
  category?: Category
  selectCategory: (category?: Category) => void
  search: string
  setSearch: (search: string) => void
  lines: CartLine[]
  add: (product: Product) => void
  disabled: boolean
}) {
  return (
    <section aria-label="Catálogo de venta" className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm">
      <header className="grid gap-4 p-4 sm:p-5">
        <h2 className="text-lg font-semibold text-ink">Catálogo</h2>
        <div className="grid min-w-0 items-start gap-3 sm:grid-cols-2">
          <TextField id="sale-catalog-search" label="Buscar por nombre o SKU" type="search" icon={PackageSearch}
            value={search} maxLength={150} onChange={event => setSearch(event.target.value)} />
          <CategoryPicker label="Filtrar por categoría" value={category?.id} initialCategory={category}
            activeOnly clearable select={selectCategory} />
        </div>
      </header>
      {result.status === 'loading' && <div className="border-t border-slate-100 px-4 py-7 sm:px-5">
        <LoadingStatus label="Cargando catálogo…" />
      </div>}
      {result.status === 'error' && <div className="grid gap-3 border-t border-slate-100 p-4 sm:p-5">
        <Feedback message={result.message} />
        <Button variant="secondary" className="w-fit" onClick={retry}>Volver a intentar</Button>
      </div>}
      {result.status === 'ready' && <>
        {result.data.items.length === 0 ?
          <p className="border-t border-slate-100 px-4 py-7 text-sm text-slate-600 sm:px-5">No se encontraron productos.</p>
          : <ul className="divide-y divide-slate-100 border-t border-slate-100">
            {result.data.items.map(product => {
              const line = lines.find(line => line.product.id === product.id)
              const quantity = line ? readQuantity(line.quantity) : 0
              const available = canSell(product)
              const atLimit = quantity !== undefined && quantity >= product.stockQuantity

              return <li key={product.id} className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-center gap-3 px-4 py-3.5 hover:bg-canvas/70 sm:px-5">
                <div className="min-w-0">
                  <p className="font-semibold wrap-anywhere text-ink">{product.name}</p>
                  <p className="mt-0.5 text-xs wrap-anywhere text-slate-600">{product.sku} · {product.category.name}</p>
                  <p className="mt-2 flex flex-wrap items-center gap-x-3 gap-y-1.5 text-sm">
                    <span className="font-bold wrap-anywhere text-ink tabular-nums">{formatPen(product.unitPrice)}</span>
                    <span className={`rounded-md px-2 py-0.5 text-xs font-semibold ${available ? 'bg-teal-50 text-teal-800' : 'bg-rose-50 text-rose-800'}`}>
                      {available ? `${product.stockQuantity} disponibles` : 'Agotado'}
                    </span>
                  </p>
                </div>
                <Button variant="secondary" onClick={() => add(product)}
                  disabled={disabled || !available || atLimit || quantity === undefined}
                  aria-label={`Agregar ${product.name}`}>
                  <Plus size={16} aria-hidden="true" /><span className="hidden min-[400px]:inline">Agregar</span>
                </Button>
              </li>
            })}
          </ul>}
        <div className="border-t border-slate-100 p-4 sm:px-5">
          <Pagination page={page} size={result.data.size} total={result.data.totalElements} changePage={changePage} />
        </div>
      </>}
    </section>
  )
}
