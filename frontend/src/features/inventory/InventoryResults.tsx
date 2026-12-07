import { useEffect } from 'react'
import type { ReactNode } from 'react'
import { PackageSearch } from 'lucide-react'
import type { QueryResult } from '../../api/useApiQuery'
import { Button } from '../../components/ui/Button'
import { Feedback, LoadingStatus } from '../../components/ui/Feedback'
import { Pagination } from '../../components/ui/Pagination'
import type { Page } from '../catalog/catalog-api'

export function InventoryResults<T>({ result, label, refresh, changePage, render }: {
  result: QueryResult<Page<T>>
  label: string
  refresh: () => void
  changePage: (page: number) => void
  render: (items: T[]) => ReactNode
}) {
  const page = result.status === 'ready' ? result.data.page : 0
  const lastPage = result.status === 'ready'
    ? Math.max(0, Math.ceil(result.data.totalElements / result.data.size) - 1) : page

  useEffect(() => {
    if (page > lastPage) changePage(lastPage)
  }, [page, lastPage, changePage])

  if (result.status === 'loading' || page > lastPage) {
    return <div className="border-t border-slate-100 px-4 py-7 sm:px-5"><LoadingStatus label={`Cargando ${label}…`} /></div>
  }
  if (result.status === 'error') {
    return <div className="grid gap-3 border-t border-slate-100 px-4 py-5 sm:px-5">
      <Feedback message={result.message} />
      <Button variant="secondary" className="w-fit" onClick={refresh}>Volver a intentar</Button>
    </div>
  }

  return <>
    {result.data.items.length > 0 ? render(result.data.items) :
      <p className="flex items-center gap-2 border-t border-slate-100 px-4 py-7 text-sm text-slate-600 sm:px-5">
        <PackageSearch size={19} aria-hidden="true" /> No se encontraron {label}.
      </p>}
    <div className="border-t border-slate-100 p-4 sm:px-5">
      <Pagination page={page} size={result.data.size} total={result.data.totalElements} changePage={changePage} />
    </div>
  </>
}
