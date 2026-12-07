import { ChevronLeft, ChevronRight } from 'lucide-react'
import { Button } from './Button'

interface PaginationProps {
  page: number
  size: number
  total: number
  changePage: (page: number) => void
}

export function Pagination({ page, size, total, changePage }: PaginationProps) {
  const pages = Math.max(1, Math.ceil(total / size))
  const first = total > 0 ? Math.min(page * size + 1, total) : 0
  const last = Math.min((page + 1) * size, total)

  return (
    <nav aria-label="Paginación" className="flex flex-wrap items-center justify-between gap-3 text-sm text-slate-600">
      <span>{first}–{last} de {total}</span>
      <div className="flex items-center gap-2">
        <Button variant="secondary" className="min-w-11 px-2" disabled={page === 0}
          onClick={() => changePage(page - 1)} aria-label="Página anterior" title="Página anterior">
          <ChevronLeft size={17} aria-hidden="true" />
        </Button>
        <span>Página {page + 1} de {pages}</span>
        <Button variant="secondary" className="min-w-11 px-2" disabled={page + 1 >= pages}
          onClick={() => changePage(page + 1)} aria-label="Página siguiente" title="Página siguiente">
          <ChevronRight size={17} aria-hidden="true" />
        </Button>
      </div>
    </nav>
  )
}
