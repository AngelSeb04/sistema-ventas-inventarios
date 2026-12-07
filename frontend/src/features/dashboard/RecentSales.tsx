import { ReceiptText } from 'lucide-react'
import type { RecentSale } from './dashboard-api'
import { formatCount, formatPen, formatSaleTime } from './format'

export function RecentSales({ sales, ownSales }: { sales: RecentSale[]; ownSales: boolean }) {
  return (
    <section className="min-w-0 rounded-2xl border border-slate-200 bg-white shadow-sm" aria-labelledby="recent-sales-title">
      <header className="px-4 pt-4 pb-3 sm:px-5 sm:pt-5">
        <h2 id="recent-sales-title" className="text-base font-semibold text-ink">Ventas recientes</h2>
        <p className="mt-1 text-sm text-slate-600">{ownSales ? 'Tus últimas cinco ventas' : 'Últimas cinco ventas de todos los usuarios'}</p>
      </header>
      {sales.length === 0 ? (
        <p className="flex items-center gap-3 border-t border-slate-100 px-4 py-6 text-sm text-slate-600 sm:px-5">
          <ReceiptText size={19} className="shrink-0 text-teal-700" aria-hidden="true" />
          {ownSales ? 'Aún no tienes ventas registradas.' : 'Aún no hay ventas registradas.'}
        </p>
      ) : (
        <div className="overflow-x-auto rounded-b-2xl focus-visible:outline-offset-[-3px]"
          role="region" aria-labelledby="recent-sales-title" tabIndex={0}>
          <table className="w-full min-w-[34rem] text-left text-sm">
            <thead className="border-y border-slate-100 bg-canvas text-xs font-medium text-slate-600">
              <tr>
                <th scope="col" className="px-4 py-2.5 sm:px-5">Venta</th>
                <th scope="col" className="px-4 py-2.5 whitespace-nowrap">Fecha y hora (Lima)</th>
                <th scope="col" className="px-4 py-2.5">Vendedor</th>
                <th scope="col" className="px-4 py-2.5 text-right">Unidades</th>
                <th scope="col" className="px-4 py-2.5 text-right sm:pr-5">Importe</th>
              </tr>
            </thead>
            <tbody className="divide-y divide-slate-100 text-slate-700">
              {sales.map(sale => (
                <tr key={sale.id}>
                  <th scope="row" className="px-4 py-3 font-semibold text-ink tabular-nums sm:px-5">#{sale.id}</th>
                  <td className="px-4 py-3 whitespace-nowrap tabular-nums">
                    <time dateTime={sale.soldAt}>{formatSaleTime(new Date(sale.soldAt))}</time>
                  </td>
                  <td className="px-4 py-3 wrap-anywhere">{sale.seller.username}</td>
                  <td className="px-4 py-3 text-right tabular-nums">{formatCount(sale.totalUnits)}</td>
                  <td className="px-4 py-3 text-right font-semibold whitespace-nowrap text-ink tabular-nums sm:pr-5">{formatPen(sale.totalAmount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </div>
      )}
    </section>
  )
}
