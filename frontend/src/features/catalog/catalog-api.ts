import { apiRequest } from '../../api/client'

export type CatalogKind = 'products' | 'categories'
export type CatalogPath = `/api/${CatalogKind}${string}`

export interface Category {
  id: number
  name: string
  active: boolean
}

export interface Product {
  id: number
  sku: string
  name: string
  category: Category
  unitPrice: string
  stockQuantity: number
  minimumStock: number
  active: boolean
  lowStock: boolean
}

export function isProduct(item: Product | Category): item is Product {
  return 'sku' in item
}

export interface Page<T> {
  items: T[]
  page: number
  size: number
  totalElements: number
}

type ProductFields = { name: string; categoryId: number; unitPrice: string; minimumStock: number }
type NewProduct = ProductFields & { sku: string }

export function normalizePrice(value: string): string | undefined {
  const match = /^(\d+)(?:[.,](\d{1,2}))?$/.exec(value.trim())
  if (!match) return
  const soles = match[1].replace(/^0+(?=\d)/, '')
  const cents = (match[2] ?? '').padEnd(2, '0')
  if (soles.length > 17 || (soles === '0' && cents === '00')) return
  return `${soles}.${cents}`
}

export function saveProduct(input: ProductFields | NewProduct, id?: number) {
  const { unitPrice, ...fields } = input
  const amount = normalizePrice(unitPrice)
  if (!amount) throw new Error('Precio fuera de rango.')
  // Preserve the decimal as an exact JSON numeric literal for BigDecimal.
  const body = `${JSON.stringify(fields).slice(0, -1)},"unitPrice":${amount}}`
  return apiRequest<Product>(id === undefined ? '/api/products' : `/api/products/${id}`, {
    method: id === undefined ? 'POST' : 'PUT', body,
  })
}

export function saveCategory(name: string, id?: number) {
  return apiRequest<Category>(id === undefined ? '/api/categories' : `/api/categories/${id}`, {
    method: id === undefined ? 'POST' : 'PUT', body: { name },
  })
}

export function setCatalogStatus(kind: CatalogKind, id: number, active: boolean) {
  return apiRequest<Product | Category>(`/api/${kind}/${id}/status`, { method: 'PATCH', body: { active } })
}
