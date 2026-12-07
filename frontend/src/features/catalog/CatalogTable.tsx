import { Pencil, Power } from 'lucide-react'
import { formatPen } from '../../lib/money'
import type { CatalogAction } from './CatalogDialog'
import { StatusLabel } from '../../components/ui/StatusLabel'
import type { CatalogKind, Category, Product } from './catalog-api'

const productHeaders = ['Producto / SKU', 'Categoría', 'Precio', 'Existencias', 'Stock mínimo', 'Estado']
const categoryHeaders = ['Categoría', 'Estado']

export function CatalogTable({ kind, items, editable, open }: {
  kind: CatalogKind
  items: (Product | Category)[]
  editable: boolean
  open: (action: CatalogAction) => void
}) {
  const isProduct = kind === 'products'
  const headings = isProduct ? productHeaders : categoryHeaders
  const label = isProduct ? 'Tabla de productos' : 'Tabla de categorías'

  return (
    <div role="region" aria-label={label} tabIndex={0} className="overflow-x-auto focus-visible:outline-offset-[-3px]">
      <table className={`w-full text-left text-sm ${isProduct ? 'min-w-[48rem]' : 'min-w-[19rem]'}`}>
        <caption className="sr-only">{label}</caption>
        <thead className="border-y border-slate-200 bg-canvas text-xs text-slate-600">
          <tr>
            {headings.map(heading => (
              <th key={heading} scope="col" className="px-3 py-3 font-semibold whitespace-nowrap first:pl-4 last:pr-4">{heading}</th>
            ))}
            {editable && <th scope="col" className="px-3 py-3 text-right font-semibold last:pr-4">Acciones</th>}
          </tr>
        </thead>
        <tbody className="divide-y divide-slate-100 text-slate-700">
          {items.map(item => (
            <tr key={item.id} className="hover:bg-canvas/70">
              <th scope="row" className="max-w-64 py-3 pr-3 pl-4">
                <button type="button" onClick={() => open({ type: 'view', id: item.id })}
                  className="cursor-pointer rounded text-left font-semibold wrap-anywhere text-teal-800 hover:underline"
                  aria-label={`Ver detalle de ${item.name}`}>
                  {item.name}
                </button>
                {'sku' in item && <span className="mt-0.5 block text-xs font-normal wrap-anywhere text-slate-600">{item.sku}</span>}
              </th>
              {'sku' in item && <>
                <td className="max-w-44 px-3 py-3 wrap-anywhere">{item.category.name}</td>
                <td className="px-3 py-3 font-semibold whitespace-nowrap text-ink tabular-nums">{formatPen(item.unitPrice)}</td>
                <td className="px-3 py-3 tabular-nums">
                  <span className="font-semibold text-ink">{item.stockQuantity}</span>
                  {item.lowStock && <span className="mt-1 block w-fit rounded-md bg-amber-50 px-2 py-0.5 text-xs font-medium whitespace-nowrap text-amber-800">Stock bajo</span>}
                </td>
                <td className="px-3 py-3 tabular-nums">{item.minimumStock}</td>
              </>}
              <td className="px-3 py-3 last:pr-4"><StatusLabel active={item.active} /></td>
              {editable && (
                <td className="px-3 py-3 last:pr-4">
                  <div className="flex justify-end gap-1">
                    <button type="button" onClick={() => open({ type: 'edit', id: item.id })}
                      aria-label={`Editar ${item.name}`} title="Editar"
                      className="grid size-10 shrink-0 cursor-pointer place-items-center rounded-lg text-teal-800 hover:bg-teal-50">
                      <Pencil size={17} aria-hidden="true" />
                    </button>
                    <button type="button" onClick={() => open({ type: 'status', item })}
                      aria-label={`${item.active ? 'Desactivar' : 'Activar'} ${item.name}`} title={item.active ? 'Desactivar' : 'Activar'}
                      className="grid size-10 shrink-0 cursor-pointer place-items-center rounded-lg text-slate-700 hover:bg-slate-100">
                      <Power size={17} aria-hidden="true" />
                    </button>
                  </div>
                </td>
              )}
            </tr>
          ))}
        </tbody>
      </table>
    </div>
  )
}
