import { Boxes, ChartNoAxesCombined, ClipboardList, PackageSearch, ShoppingCart, UsersRound } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import type { Role } from '../features/auth/session-api'

interface AppModule {
  path: ModulePath
  title: string
  icon: LucideIcon
  roles: readonly Role[]
}

const bothRoles = ['ADMIN', 'VENDEDOR'] as const
export const dashboardPath = '/dashboard'
export const newSalePath = '/ventas/nueva'
export const productsPath = '/productos'
export const inventoryPath = '/inventario'
export const salesHistoryPath = '/ventas/historial'
export const usersPath = '/usuarios'

export type ModulePath = typeof dashboardPath | typeof newSalePath | typeof productsPath
  | typeof inventoryPath | typeof salesHistoryPath | typeof usersPath

export const modules: readonly AppModule[] = [
  { path: dashboardPath, title: 'Dashboard', icon: ChartNoAxesCombined, roles: bothRoles },
  { path: newSalePath, title: 'Nueva venta', icon: ShoppingCart, roles: bothRoles },
  { path: productsPath, title: 'Productos y categorías', icon: PackageSearch, roles: bothRoles },
  { path: inventoryPath, title: 'Inventario', icon: Boxes, roles: ['ADMIN'] },
  { path: salesHistoryPath, title: 'Historial de ventas', icon: ClipboardList, roles: bothRoles },
  { path: usersPath, title: 'Usuarios', icon: UsersRound, roles: ['ADMIN'] },
]
