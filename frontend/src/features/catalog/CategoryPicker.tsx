import { useId, useRef, useState } from 'react'
import { Check, ChevronDown, Search } from 'lucide-react'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { Pagination } from '../../components/ui/Pagination'
import type { Category, CatalogPath, Page } from './catalog-api'
import { useApiQuery } from '../../api/useApiQuery'

const size = 8

export function CategoryPicker({ label, value, initialCategory, select, activeOnly, clearable, disabled, error, floating }: {
  label: string
  value: number | undefined
  initialCategory?: Category
  select: (category: Category | undefined) => void
  activeOnly: boolean
  clearable?: boolean
  disabled?: boolean
  error?: string
  floating?: boolean
}) {
  const id = useId()
  const toggle = useRef<HTMLButtonElement>(null)
  const [open, setOpen] = useState(false)
  const [search, setSearch] = useState('')
  const [page, setPage] = useState(0)
  const [lastChoice, setLastChoice] = useState<Category>()
  const cached = [lastChoice, initialCategory].find(category => category && category.id === value)
  const { result: detail } = useApiQuery<Category>(value && !cached ? `/api/categories/${value}` : null)
  const category = cached ?? (detail.status === 'ready' ? detail.data : undefined)
  const options = new URLSearchParams({ page: String(page), size: String(size), sort: 'name,asc', search: search.trim() })
  if (activeOnly) options.set('active', 'true')
  const path: CatalogPath = `/api/categories?${options}`
  const { result, refresh } = useApiQuery<Page<Category>>(open ? path : null, 250)

  function choose(option: Category | undefined) {
    setLastChoice(option)
    select(option)
    setOpen(false)
    toggle.current?.focus()
  }

  return (
    <div className="relative grid min-w-0 gap-1.5" onKeyDown={event => {
      if (floating && open && event.key === 'Escape') {
        event.stopPropagation()
        setOpen(false)
        toggle.current?.focus()
      }
    }}>
      <span id={`${id}-label`} className="text-sm font-semibold text-slate-800">{label}</span>
      <button ref={toggle} type="button" disabled={disabled} aria-labelledby={`${id}-label ${id}-value`}
        aria-expanded={open} aria-controls={open ? `${id}-options` : undefined}
        aria-invalid={Boolean(error)} aria-describedby={error ? `${id}-error` : undefined}
        onClick={() => {
          if (!open) {
            setSearch('')
            setPage(0)
          }
          setOpen(!open)
        }}
        className="flex min-h-11 min-w-0 cursor-pointer items-center justify-between gap-2 rounded-xl border border-slate-300 bg-white px-3 py-2 text-left text-sm disabled:opacity-60">
        <span id={`${id}-value`} className="min-w-0 truncate">
          {category?.name ?? (value ? `Categoría #${value}` : clearable ? 'Todas las categorías' : 'Selecciona una categoría')}
        </span>
        <ChevronDown size={16} className="shrink-0 text-slate-600" aria-hidden="true" />
      </button>
      {error && <p id={`${id}-error`} className="text-sm text-rose-800">{error}</p>}
      {open && (
        <div id={`${id}-options`} className={`grid gap-2 rounded-xl border border-slate-200 bg-canvas p-3 ${floating
          ? 'lg:absolute lg:top-full lg:right-0 lg:z-10 lg:mt-1 lg:max-h-[48dvh] lg:w-[max(100%,15rem)] lg:overflow-y-auto lg:shadow-md'
          : ''}`}>
          <label className="text-sm font-medium" htmlFor={`${id}-search`}>Buscar categoría</label>
          <div className="text-field">
            <Search size={16} aria-hidden="true" />
            <input id={`${id}-search`} type="search" placeholder="Ej. almacenamiento" value={search} maxLength={150} disabled={disabled}
              onKeyDown={event => { if (event.key === 'Enter') event.preventDefault() }}
              onChange={event => { setSearch(event.target.value); setPage(0) }} />
          </div>
          {clearable && <Button variant="secondary" disabled={disabled} onClick={() => choose(undefined)}>Todas las categorías</Button>}
          {result.status === 'loading' && <LoadingStatus label="Cargando categorías…" />}
          {result.status === 'error' && <>
            <Feedback message={result.message} />
            <Button variant="secondary" onClick={refresh}>Volver a intentar</Button>
          </>}
          {result.status === 'ready' && <>
            {result.data.items.length === 0 && <p className="text-sm text-slate-600">No se encontraron categorías.</p>}
            <ul className="divide-y divide-slate-200 rounded-lg bg-white">
              {result.data.items.map(option => (
                <li key={option.id}>
                  <button type="button" disabled={disabled} onClick={() => choose(option)}
                    className="flex min-h-10 w-full cursor-pointer items-center justify-between gap-2 px-3 py-2 text-left text-sm hover:bg-teal-50">
                    <span className="min-w-0 wrap-anywhere">{option.name}{option.active ? '' : ' (inactiva)'}</span>
                    {option.id === value && <Check size={16} className="shrink-0 text-teal-700" aria-label="Seleccionada" />}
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
