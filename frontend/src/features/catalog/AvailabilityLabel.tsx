import type { Product } from './catalog-api'

export function AvailabilityLabel({ product }: { product: Product }) {
  const available = product.active && product.category.active
  const style = !available ? 'bg-slate-100 text-slate-700' : product.stockQuantity === 0 ? 'bg-rose-50 text-rose-800'
    : product.lowStock ? 'bg-amber-50 text-amber-800' : 'bg-teal-50 text-teal-800'
  const label = !available ? 'No disponible' : product.stockQuantity === 0 ? 'Agotado'
    : product.lowStock ? 'Stock bajo' : 'Disponible'
  return <span className={`inline-flex rounded-md px-2 py-0.5 text-xs font-medium whitespace-nowrap ${style}`}>{label}</span>
}
