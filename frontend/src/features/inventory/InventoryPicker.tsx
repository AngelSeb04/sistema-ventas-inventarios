import { useId, useRef, useState } from 'react'
import { ChevronDown, Search } from 'lucide-react'
import type { ApiPath } from '../../api/client'
import { useApiQuery } from '../../api/useApiQuery'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { Pagination } from '../../components/ui/Pagination'
import type { Page, Product } from '../catalog/catalog-api'
import { stockPath } from './inventory-api'
import type { UserAccount } from '../users/users-api'

const size = 8
type Option = Product | UserAccount
const optionLabel = (option: Option) => 'sku' in option ? `${option.name} · ${option.sku}` : option.username

export function InventoryPicker({ kind, value, select, selectedLabel, activeOnly, clearable, disabled, error, label: labelOverride, allLabel }: {
  kind: 'product' | 'user'
  value?: number
  select: (id?: number) => void
  selectedLabel?: string
  activeOnly?: boolean
  clearable?: boolean
  disabled?: boolean
  error?: string
  label?: string
  allLabel?: string
}) {
  const id = useId()
  const toggle = useRef<HTMLButtonElement>(null)
  const [open, setOpen] = useState(false)
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [lastChoice, setLastChoice] = useState<Option>()
  const product = kind === 'product'
  const label = labelOverride ?? (product ? 'Producto' : 'Usuario responsable')
  const cached = (lastChoice?.id === value && lastChoice ? optionLabel(lastChoice) : undefined) ?? selectedLabel
  const detailPath: ApiPath | null = clearable && value && !cached
    ? `/api/${product ? 'products' : 'users'}/${value}` : null
  const { result: detail } = useApiQuery<Option>(detailPath)
  const current = cached ?? (detail.status === 'ready' ? optionLabel(detail.data) : undefined)
  const query = new URLSearchParams({ page: String(page), size: String(size) })
  if (product) {
    query.set('sort', 'name,asc')
    if (search.trim()) query.set('search', search.trim())
    if (activeOnly) query.set('active', 'true')
  }
  const path: ApiPath = `${product ? stockPath : '/api/users'}?${query}`
  const { result, refresh } = useApiQuery<Page<Option>>(open ? path : null, 250)

  function choose(option?: Option) {
    setLastChoice(option)
    select(option?.id)
    setOpen(false)
    toggle.current?.focus()
  }

  const anyLabel = allLabel ?? (product ? 'Todos los productos' : 'Todos los usuarios')

  return (
    <div className="grid min-w-0 gap-1.5">
      <span id={`${id}-label`} className="text-sm font-semibold text-slate-800">{label}</span>
      <button type="button" ref={toggle} aria-labelledby={`${id}-label ${id}-value`} aria-expanded={open}
        aria-controls={open ? `${id}-options` : undefined} aria-invalid={Boolean(error)}
        aria-describedby={error ? `${id}-error` : undefined} disabled={disabled}
        onClick={() => {
          if (!open) { setSearch(''); setPage(0) }
          setOpen(!open)
        }}
        className="flex min-h-11 w-full min-w-0 cursor-pointer items-center justify-between gap-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-left text-sm disabled:opacity-60">
        <span id={`${id}-value`} className="truncate">
          {current ?? (value ? `#${value}` : clearable ? anyLabel : 'Selecciona un producto')}
        </span>
        <ChevronDown size={16} className="shrink-0 text-slate-600" aria-hidden="true" />
      </button>
      {error && <p id={`${id}-error`} className="text-sm text-rose-800">{error}</p>}
      {open && (
        <div id={`${id}-options`} className="grid min-w-0 gap-2 rounded-xl border border-slate-200 bg-canvas p-3">
          {product && <>
            <label htmlFor={`${id}-search`} className="text-sm font-medium">Buscar producto por nombre o SKU</label>
            <div className="text-field">
              <Search size={16} aria-hidden="true" />
              <input id={`${id}-search`} type="search" placeholder="Ej. teclado o DEMO-001" value={search} maxLength={150} disabled={disabled}
                onKeyDown={event => { if (event.key === 'Enter') event.preventDefault() }}
                onChange={event => { setSearch(event.target.value); setPage(0) }} />
            </div>
          </>}
          {clearable && <Button variant="secondary" disabled={disabled} onClick={() => choose()}>{anyLabel}</Button>}
          {result.status === 'loading' && <LoadingStatus label={product ? 'Cargando productos…' : 'Cargando usuarios…'} />}
          {result.status === 'error' && <>
            <Feedback message={result.message} />
            <Button variant="secondary" onClick={refresh}>Volver a intentar</Button>
          </>}
          {result.status === 'ready' && <>
            {result.data.items.length === 0 && <p className="text-sm text-slate-600">No hay resultados.</p>}
            <ul className="max-h-52 divide-y divide-slate-200 overflow-y-auto rounded-lg bg-white">
              {result.data.items.map(option => (
                <li key={option.id}>
                  <button type="button" disabled={disabled} onClick={() => choose(option)}
                    className="min-h-10 w-full cursor-pointer px-3 py-2 text-left text-sm wrap-anywhere hover:bg-teal-50">
                    {optionLabel(option)}{option.active ? '' : ' (inactivo)'}
                  </button>
                </li>
              ))}
            </ul>
            {(result.data.totalElements > size || page > 0) &&
              <Pagination page={page} size={size} total={result.data.totalElements} changePage={setPage} />}
          </>}
        </div>
      )}
    </div>
  )
}
