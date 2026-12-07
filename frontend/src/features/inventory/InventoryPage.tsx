import { Boxes, ClipboardList } from 'lucide-react'
import { Link, useSearchParams } from 'react-router'
import { inventoryPath } from '../../app/modules'
import { MovementList } from './MovementList'
import { StockList } from './StockList'

const tabs = [
  { key: 'stock', label: 'Existencias', icon: Boxes, to: inventoryPath },
  { key: 'movements', label: 'Movimientos', icon: ClipboardList, to: `${inventoryPath}?tab=movimientos` },
]

export function InventoryPage() {
  const [params] = useSearchParams()
  const selected = params.get('tab') === 'movimientos' ? 'movements' : 'stock'

  return (
    <div className="grid min-w-0 gap-3">
      <header>
        <h1 className="page-title">Inventario</h1>
        <p className="mt-1 text-sm leading-relaxed text-slate-600">Consulta existencias, registra entradas y ajustes, y revisa el historial.</p>
      </header>
      <nav aria-label="Secciones de inventario" className="flex w-fit max-w-full flex-wrap gap-1 rounded-xl border border-slate-200 bg-white p-1 shadow-sm">
        {tabs.map(({ key, label, icon: Icon, to }) => (
          <Link key={key} to={to} aria-current={selected === key ? 'page' : undefined}
            className={`inline-flex min-h-10 items-center gap-2 rounded-lg px-3 py-1.5 text-sm font-semibold ${
              selected === key ? 'bg-teal-50 text-teal-900' : 'text-slate-600 hover:bg-canvas'
            }`}>
            <Icon size={17} aria-hidden="true" /> {label}
          </Link>
        ))}
      </nav>
      {selected === 'stock' ? <StockList /> : <MovementList />}
    </div>
  )
}
