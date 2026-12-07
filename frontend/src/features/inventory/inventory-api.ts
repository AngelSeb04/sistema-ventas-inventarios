import { apiRequest } from '../../api/client'
import type { ApiError } from '../../api/client'

export type MovementType = 'ENTRY' | 'ADJUSTMENT' | 'SALE'
export type AdjustmentDirection = 'INCREASE' | 'DECREASE'
export type Operation = 'entry' | 'adjustment'

export interface Movement {
  id: number
  productId: number
  sku: string
  productName: string
  userId: number
  username: string
  type: MovementType
  quantityDelta: number
  occurredAt: string
  reason: string | null
  saleItemId: number | null
}

export interface InventoryUser {
  id: number
  username: string
  role: 'ADMIN' | 'VENDEDOR'
  active: boolean
  createdAt: string
}

interface EntryRequest {
  productId: number
  quantity: number
  reason: string
}

export const stockPath = '/api/inventory/stock'
export const movementsPath = '/api/inventory/movements'

export function registerEntry(body: EntryRequest) {
  return apiRequest<Movement>('/api/inventory/entries', { method: 'POST', body: { ...body } })
}

export function registerAdjustment(body: EntryRequest & { direction: AdjustmentDirection }) {
  return apiRequest<Movement>('/api/inventory/adjustments', { method: 'POST', body: { ...body } })
}

export function isUncertain(error: ApiError | undefined) {
  return error?.kind === 'connection' || error?.status === 502 || error?.status === 504
}
