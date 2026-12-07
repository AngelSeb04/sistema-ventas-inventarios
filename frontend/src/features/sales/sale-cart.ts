import type { Product } from '../catalog/catalog-api'

export interface CartLine {
  product: Product
  quantity: string
}

export const maxSaleCents = 9999999999999999999n

export function canSell(product: Product) {
  return product.active && product.category.active && product.stockQuantity > 0
}

export function readQuantity(value: string): number | undefined {
  if (!/^\d+$/.test(value.trim())) return
  const amount = Number(value)
  return amount >= 1 && amount <= 2147483647 ? amount : undefined
}

export function quantityError(line: CartLine): string | undefined {
  const { product } = line
  if (!product.active || !product.category.active) return 'Este producto ya no está activo para la venta.'
  if (product.stockQuantity === 0) return 'Este producto está agotado.'
  const quantity = readQuantity(line.quantity)
  if (quantity === undefined) return 'Ingresa una cantidad entera mayor que cero.'
  if (quantity > product.stockQuantity) return `Solo hay ${product.stockQuantity} unidades disponibles.`
}
