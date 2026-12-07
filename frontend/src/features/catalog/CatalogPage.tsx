import { useEffect, useState } from 'react'
import { FolderOpen, PackageSearch, Plus, Search } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { productsPath } from '../../app/modules'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { Pagination } from '../../components/ui/Pagination'
import { SelectField } from '../../components/ui/SelectField'
import { TextField } from '../../components/ui/TextField'
import type { Role } from '../auth/session-api'
import { CatalogDialog } from './CatalogDialog'
import type { CatalogAction } from './CatalogDialog'
import { CatalogTable } from './CatalogTable'
import { CategoryPicker } from './CategoryPicker'
import type { CatalogKind, CatalogPath, Category, Page, Product } from './catalog-api'
import { useApiQuery } from '../../api/useApiQuery'

const pageSize = 10
const sortFields = {
  products: { id: 'Registro', name: 'Nombre', sku: 'SKU', unitPrice: 'Precio', stockQuantity: 'Existencias', minimumStock: 'Stock mínimo', active: 'Estado' },
  categories: { id: 'Registro', name: 'Nombre', active: 'Estado' },
}

function CatalogList({ kind, editable }: { kind: CatalogKind; editable: boolean }) {
  const [params, setParams] = useSearchParams()
  const [action, setAction] = useState<CatalogAction>()
  const [success, setSuccess] = useState<string>()
  const isProduct = kind === 'products'
  const label = isProduct ? 'productos' : 'categorías'
  const search = (params.get('search') ?? '').slice(0, 150)
  const active = editable && ['true', 'false'].includes(params.get('active') ?? '') ? params.get('active') ?? '' : ''
  const rawPage = Number(params.get('page'))
  const page = Number.isInteger(rawPage) && rawPage >= 0 && rawPage <= Math.floor(2147483647 / pageSize) ? rawPage : 0
  const rawCategory = Number(params.get('categoryId'))
  const categoryId = isProduct && Number.isSafeInteger(rawCategory) && rawCategory > 0 ? rawCategory : undefined
  const lowStock = isProduct && params.get('lowStock') === 'true'
  const [sortField, sortDirection] = (params.get('sort') ?? '').split(',')
  const fields = sortFields[kind]
  const field = Object.hasOwn(fields, sortField) ? sortField : 'id'
  const direction = sortDirection === 'desc' ? 'desc' : 'asc'

  const query = new URLSearchParams({ page: String(page), size: String(pageSize), sort: `${field},${direction}` })
  if (search.trim()) query.set('search', search.trim())
  if (active) query.set('active', active)
  if (categoryId) query.set('categoryId', String(categoryId))
  if (lowStock) query.set('lowStock', 'true')
  const path: CatalogPath = `/api/${kind}?${query}`
  const { result, refresh } = useApiQuery<Page<Product | Category>>(path, 250)
  const maxPage = result.status === 'ready' ? Math.max(0, Math.ceil(result.data.totalElements / pageSize) - 1) : page

  useEffect(() => {
    if (page <= maxPage) return
    setParams(previous => {
      const next = new URLSearchParams(previous)
      if (maxPage === 0) next.delete('page')
      else next.set('page', String(maxPage))
      return next
    }, { replace: true })
  }, [maxPage, page, setParams])

  function change(key: string, value: string, replace = false) {
    setParams(previous => {
      const next = new URLSearchParams(previous)
      if (key !== 'page') next.delete('page')
      if (value) next.set(key, value)
      else next.delete(key)
      return next
    }, { replace })
  }

  function open(next: CatalogAction) {
    if (!editable && next.type !== 'view') return
    setSuccess(undefined)
    setAction(next)
  }

  return (
    <>
      <section aria-label={isProduct ? 'Productos' : 'Categorías'} className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm">
        <div className="module-filters grid gap-2.5 px-4 py-3 sm:px-5">
          <div className="flex flex-wrap items-end justify-between gap-3">
            <h2 className="text-lg font-semibold text-ink">{isProduct ? 'Productos' : 'Categorías'}</h2>
            {editable && <Button onClick={() => open({ type: 'create' })}>
              <Plus size={17} aria-hidden="true" /> {isProduct ? 'Registrar producto' : 'Registrar categoría'}
            </Button>}
          </div>
          {success && <Feedback message={success} tone="success" />}
          <div className="grid min-w-0 items-start gap-2.5 sm:grid-cols-2 xl:grid-cols-4">
            <TextField id="catalog-search" label={isProduct ? 'Buscar por nombre o SKU' : 'Buscar por nombre'}
              type="search" icon={Search} placeholder={isProduct ? 'Ej. teclado o DEMO-001' : 'Ej. almacenamiento'} maxLength={150} value={search}
              onChange={event => change('search', event.target.value, true)} />
            {isProduct && <CategoryPicker label="Filtrar por categoría" value={categoryId} clearable activeOnly={!editable}
              select={category => change('categoryId', category ? String(category.id) : '')} />}
            {editable && <SelectField label="Estado" value={active} onChange={event => change('active', event.target.value)}>
              <option value="">Todos los estados</option><option value="true">Activos</option><option value="false">Inactivos</option>
            </SelectField>}
            <SelectField label="Ordenar por" value={`${field},${direction}`} onChange={event => change('sort', event.target.value)}>
              {Object.entries(fields).flatMap(([key, text]) => [
                <option key={`${key},asc`} value={`${key},asc`}>{text} · Ascendente</option>,
                <option key={`${key},desc`} value={`${key},desc`}>{text} · Descendente</option>,
              ])}
            </SelectField>
          </div>
          {isProduct && (
            <label className="flex w-fit cursor-pointer items-center gap-2 rounded-lg bg-canvas px-3 py-1.5 text-sm font-medium text-slate-700">
              <input type="checkbox" className="size-4 accent-teal-700" checked={lowStock}
                onChange={event => change('lowStock', event.target.checked ? 'true' : '')} />
              Solo productos con stock bajo
            </label>
          )}
        </div>
        {result.status === 'loading' && <div className="border-t border-slate-100 px-4 py-7 sm:px-5"><LoadingStatus label={`Cargando ${label}…`} /></div>}
        {result.status === 'error' && (
          <div className="grid gap-3 border-t border-slate-100 px-4 py-5 sm:px-5">
            <Feedback message={result.message} />
            <Button variant="secondary" className="w-fit" onClick={refresh}>Volver a intentar</Button>
          </div>
        )}
        {result.status === 'ready' && <>
          {result.data.items.length > 0 ? <CatalogTable kind={kind} items={result.data.items} editable={editable} open={open} />
            : <p className="flex items-center gap-2 border-t border-slate-100 px-4 py-7 text-sm text-slate-600 sm:px-5">
              <PackageSearch size={19} aria-hidden="true" /> No se encontraron {label}.
            </p>}
          <div className="border-t border-slate-100 px-4 py-2 sm:px-5">
            <Pagination page={result.data.page} size={result.data.size} total={result.data.totalElements}
              changePage={next => change('page', next ? String(next) : '')} />
          </div>
        </>}
      </section>
      {action && (editable || action.type === 'view') && (
        <CatalogDialog kind={kind} action={action} close={() => setAction(undefined)} saved={message => {
          setSuccess(message)
          setAction(undefined)
          refresh()
        }} />
      )}
    </>
  )
}

export function CatalogPage({ role }: { role: Role }) {
  const [params] = useSearchParams()
  const kind = params.get('tab') === 'categorias' ? 'categories' : 'products'

  return (
    <div className="grid min-w-0 gap-3">
      <header>
        <h1 className="page-title">Productos y categorías</h1>
        <p className="mt-1 text-sm leading-relaxed text-slate-600">
          {role === 'ADMIN' ? 'Administra el catálogo y consulta precios y existencias.' : 'Consulta los productos y categorías activos del catálogo.'}
        </p>
      </header>
      <nav aria-label="Secciones del catálogo" className="flex w-fit max-w-full flex-wrap gap-1 rounded-xl border border-slate-200 bg-white p-1 shadow-sm">
        {[
          { type: 'products', label: 'Productos', icon: PackageSearch, to: productsPath },
          { type: 'categories', label: 'Categorías', icon: FolderOpen, to: `${productsPath}?tab=categorias` },
        ].map(({ type, label, icon: Icon, to }) => (
          <Link key={type} to={to} aria-current={kind === type ? 'page' : undefined}
            className={`inline-flex min-h-10 items-center gap-2 rounded-lg px-3 py-1.5 text-sm font-semibold ${
              kind === type ? 'bg-teal-50 text-teal-900' : 'text-slate-600 hover:bg-canvas'
            }`}>
            <Icon size={17} aria-hidden="true" /> {label}
          </Link>
        ))}
      </nav>
      <CatalogList key={kind} kind={kind} editable={role === 'ADMIN'} />
    </div>
  )
}
