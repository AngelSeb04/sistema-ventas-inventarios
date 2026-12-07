import { ApiError, apiRequest } from '../../api/client'

export interface SaleLineRequest {
  productId: number
  quantity: number
}

interface ConfirmedSaleLine extends SaleLineRequest {
  id: number
  sku: string
  productName: string
  unitPrice: string
  subtotal: string
}

export interface ConfirmedSale {
  id: number
  soldAt: string
  seller: { id: number; username: string }
  items: ConfirmedSaleLine[]
  totalAmount: string
}

export interface SaleSummary {
  id: number
  soldAt: string
  seller: ConfirmedSale['seller']
  totalUnits: number
  totalAmount: string
}

const isMoney = (value: unknown) => typeof value === 'string' && /^\d+\.\d{2}$/.test(value)

export async function registerSale(items: SaleLineRequest[]): Promise<ConfirmedSale> {
  const sale = await apiRequest<ConfirmedSale>('/api/sales', {
    method: 'POST',
    expectedStatus: 201,
    body: { items: items.map(({ productId, quantity }) => ({ productId, quantity })) },
  })
  if (!sale || !Number.isInteger(sale.id) || typeof sale.soldAt !== 'string' || Number.isNaN(Date.parse(sale.soldAt))
    || typeof sale.seller?.username !== 'string' || !isMoney(sale.totalAmount) || !Array.isArray(sale.items)
    || sale.items.length !== items.length || !sale.items.every(item => item && Number.isInteger(item.id)
      && Number.isInteger(item.productId) && Number.isInteger(item.quantity) && typeof item.productName === 'string'
      && typeof item.sku === 'string' && isMoney(item.unitPrice) && isMoney(item.subtotal))) {
    throw new ApiError('connection', 'La respuesta no permite confirmar el resultado de la venta.')
  }
  return sale
}

export function isDefinitiveRejection(error: unknown): boolean {
  if (!(error instanceof ApiError) || error.kind === 'connection') return false
  return [400, 401, 403, 404, 409].includes(error.status ?? 0)
    || (error.status === 503 && error.code === 'RESOURCE_BUSY')
}
