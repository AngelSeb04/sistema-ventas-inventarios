import { apiRequest } from '../../api/client'
import type { SaleSummary } from '../sales/sales-api'

export type RecentSale = SaleSummary

export interface DashboardSummary {
  date: string
  totalAmount: string
  saleCount: number
  activeProducts: number
  lowStockProducts: number
}

export interface DailySales {
  date: string
  totalAmount: string
}

export async function getDashboard(signal: AbortSignal) {
  const [summary, trend, recentSales] = await Promise.all([
    apiRequest<DashboardSummary>('/api/dashboard/summary', { signal }),
    apiRequest<DailySales[]>('/api/dashboard/sales-trend', { signal }),
    apiRequest<RecentSale[]>('/api/dashboard/recent-sales', { signal }),
  ])
  return { summary, trend, recentSales }
}
