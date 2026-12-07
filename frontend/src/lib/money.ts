const currency = new Intl.NumberFormat('es-PE', { style: 'currency', currency: 'PEN' })

export function formatPen(amount: string): string {
  // Keep exact cents for decimal strings that exceed the precision of Number.
  const [soles, cents] = amount.split('.')
  return currency.formatToParts(BigInt(soles)).map(part => part.type === 'fraction' ? cents : part.value).join('')
}

export function toCents(amount: string): bigint {
  const [soles, cents] = amount.split('.')
  return BigInt(soles) * 100n + BigInt(cents)
}

export function formatPenCents(amount: bigint): string {
  return formatPen(`${amount / 100n}.${String(amount % 100n).padStart(2, '0')}`)
}
