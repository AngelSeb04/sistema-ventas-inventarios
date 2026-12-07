import type { DailySales } from './dashboard-api'
import { formatBusinessDate, formatPen } from './format'

const formatAxis = new Intl.NumberFormat('es-PE', {
  style: 'currency', currency: 'PEN', notation: 'compact', minimumFractionDigits: 0, maximumFractionDigits: 2,
}).format

function chartStep(peak: number): number {
  const raw = peak / 4
  const magnitude = 10 ** Math.floor(Math.log10(raw))
  const multiple = [1, 2, 2.5, 5, 10].find(value => value * magnitude >= raw) ?? 10
  return Math.max(0.01, multiple * magnitude)
}

export function SalesTrend({ days, ownSales }: { days: DailySales[]; ownSales: boolean }) {
  const amounts = days.map(day => Number(day.totalAmount))
  const peak = Math.max(0, ...amounts)
  const step = peak > 0 ? chartStep(peak) : 0
  const ticks = peak > 0 ? [4, 3, 2, 1, 0] : [0]

  return (
    <figure className="min-w-0 rounded-2xl border border-slate-200 bg-white px-4 py-3 shadow-sm sm:px-5">
      <figcaption>
        <h2 className="text-base font-semibold text-ink">Evolución de ventas</h2>
        <p className="mt-1 text-sm text-slate-600">
          {ownSales ? 'Mis ventas' : 'Ventas generales'} de los últimos siete días · PEN
        </p>
      </figcaption>
      {days.length === 0 ? (
        <p className="mt-6 rounded-xl border border-slate-200 bg-canvas px-4 py-6 text-center text-sm text-slate-600">
          No hay datos para el periodo.
        </p>
      ) : <>
        {peak === 0 && <p className="mt-4 text-sm text-slate-600">No hay ventas registradas en este periodo.</p>}
        <div aria-hidden="true" className="mt-4 grid grid-cols-[auto_minmax(0,1fr)] gap-x-2.5 sm:gap-x-4">
          <div className="relative h-32 min-w-10 text-right text-[0.65rem] text-slate-600 tabular-nums sm:h-36 sm:min-w-14 sm:text-xs">
            {ticks.map(tick => (
              <span key={tick} className="absolute right-0 translate-y-1/2 whitespace-nowrap"
                style={{ bottom: `${tick * 25}%` }}>
                {formatAxis(step * tick)}
              </span>
            ))}
          </div>
          <div className="relative min-w-0">
            <div className="pointer-events-none absolute inset-x-0 top-0 h-32 sm:h-36">
              {ticks.map(tick => (
                <span key={tick} className="absolute inset-x-0 border-t border-slate-200"
                  style={{ bottom: `${tick * 25}%` }} />
              ))}
            </div>
            <ol className="relative grid grid-cols-7">
              {days.map((day, index) => (
                <li key={day.date} className="min-w-0 text-center" title={`${formatBusinessDate(day.date)} · ${formatPen(day.totalAmount)}`}>
                  <div className="flex h-32 items-end justify-center sm:h-36">
                    <div className="w-3/5 max-w-12 rounded-t-[0.35rem] bg-accent"
                      style={{ height: `${step > 0 ? (amounts[index] / (step * 4)) * 100 : 0}%` }} />
                  </div>
                  <time dateTime={day.date} className="mt-2.5 block text-[0.65rem] font-medium text-slate-600 tabular-nums sm:text-xs">
                    {formatBusinessDate(day.date, true)}
                  </time>
                </li>
              ))}
            </ol>
          </div>
        </div>
        <details className="mt-3 border-t border-slate-100 pt-2.5 text-sm">
          <summary className="w-fit cursor-pointer rounded font-medium text-teal-800">Ver valores diarios</summary>
          <table className="mt-3 w-full max-w-lg text-left text-sm">
            <caption className="sr-only">Importes diarios en PEN</caption>
            <thead className="text-slate-600">
              <tr><th scope="col" className="py-2 font-medium">Fecha</th><th scope="col" className="py-2 text-right font-medium">Importe</th></tr>
            </thead>
            <tbody className="divide-y divide-slate-100">
              {days.map(day => (
                <tr key={day.date}>
                  <th scope="row" className="py-2 pr-2 font-medium text-slate-700"><time dateTime={day.date}>{formatBusinessDate(day.date)}</time></th>
                  <td className="py-2 text-right font-semibold break-words text-ink tabular-nums">{formatPen(day.totalAmount)}</td>
                </tr>
              ))}
            </tbody>
          </table>
        </details>
      </>}
    </figure>
  )
}
