const locale = 'es-PE'
const timeZone = 'America/Lima'
const dayNumber = new Intl.DateTimeFormat(locale, { timeZone, day: '2-digit', month: '2-digit' })
const longDay = new Intl.DateTimeFormat(locale, { timeZone, dateStyle: 'long' })

export const formatCount = new Intl.NumberFormat(locale).format
export { formatLimaDateTime as formatSaleTime } from '../../lib/lima-time'

export { formatPen } from '../../lib/money'

export function formatBusinessDate(date: string, short = false): string {
  // The API date is a Lima calendar day, not a UTC midnight instant.
  return (short ? dayNumber : longDay).format(new Date(`${date}T12:00:00Z`))
}
