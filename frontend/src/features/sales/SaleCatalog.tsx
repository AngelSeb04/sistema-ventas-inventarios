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
    <section aria-label="Catálogo de venta" className="sale-panel flex min-w-0 flex-col rounded-2xl border border-slate-200 bg-white shadow-sm">
      <header className="module-filters grid shrink-0 gap-2 px-4 py-3">
        <h2 className="text-lg font-semibold text-ink">Catálogo</h2>
        <div className="grid min-w-0 items-start gap-3 sm:grid-cols-2">
          <TextField id="sale-catalog-search" label="Buscar por nombre o SKU" type="search" icon={PackageSearch}
            placeholder="Ej. teclado o DEMO-001" value={search} maxLength={150} onChange={event => setSearch(event.target.value)} />
          <CategoryPicker label="Filtrar por categoría" value={category?.id} initialCategory={category}
            activeOnly clearable floating select={selectCategory} />
        </div>
      </header>
      <div className="sale-panel-body border-t border-slate-100"
        role="region" aria-label="Resultados del catálogo" tabIndex={0}>
        {result.status === 'loading' && <div className="px-4 py-5">
          <LoadingStatus label="Cargando catálogo…" />
        </div>}
        {result.status === 'error' && <div className="grid gap-3 p-4">
          <Feedback message={result.message} />
          <Button variant="secondary" className="w-fit" onClick={retry}>Volver a intentar</Button>
        </div>}
        {result.status === 'ready' && (result.data.items.length === 0 ?
            <p className="px-4 py-5 text-sm text-slate-600">No se encontraron productos.</p>
            : <ul className="divide-y divide-slate-100">
              {result.data.items.map(product => {
                const line = lines.find(line => line.product.id === product.id)
                const quantity = line ? readQuantity(line.quantity) : 0
                const available = canSell(product)
                const atLimit = quantity !== undefined && quantity >= product.stockQuantity

                return <li key={product.id} className="grid min-w-0 grid-cols-[minmax(0,1fr)_auto] items-center gap-2 px-4 py-2 hover:bg-canvas/70">
                  <div className="min-w-0">
                    <p className="text-sm leading-snug font-semibold wrap-anywhere text-ink">{product.name}</p>
                    <p className="mt-0.5 text-xs wrap-anywhere text-slate-600">{product.sku} · {product.category.name}</p>
                    <p className="mt-1 flex flex-wrap items-center gap-x-2 gap-y-1 text-sm">
                      <span className="font-bold wrap-anywhere text-ink tabular-nums">{formatPen(product.unitPrice)}</span>
                      <span className={`rounded-md px-2 py-0.5 text-xs font-semibold ${available ? 'bg-teal-50 text-teal-800' : 'bg-rose-50 text-rose-800'}`}>
                        {available ? `${product.stockQuantity} disponibles` : 'Agotado'}
                      </span>
                    </p>
                  </div>
                  <Button variant="secondary" onClick={() => add(product)}
                    disabled={disabled || !available || atLimit || quantity === undefined}
                    aria-label={`Agregar ${product.name}`} title={`Agregar ${product.name}`}>
                    <Plus size={16} aria-hidden="true" /><span className="hidden min-[400px]:inline">Agregar</span>
                  </Button>
                </li>
              })}
            </ul>)}
      </div>
      {result.status === 'ready' &&
        <div className="shrink-0 border-t border-slate-100 px-4 py-2">
          <Pagination page={page} size={result.data.size} total={result.data.totalElements} changePage={changePage} />
        </div>
      }
    </section>
  )
}
