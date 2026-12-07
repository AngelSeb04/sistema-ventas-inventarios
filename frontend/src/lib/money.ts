const currency = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' })

export function formatPen(amount: string): string {
  // Keep exact cents for decimal strings that exceed the precision of Number.
  const [soles, cents] = amount.split('.')
  return currency.formatToParts(BigInt(soles)).map(part => part.type === 'fraction' ? cents : part.value).join('')
}
