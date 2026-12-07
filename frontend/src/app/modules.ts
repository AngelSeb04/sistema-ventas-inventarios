import { Boxes, ChartNoAxesCombined, ClipboardList, PackageSearch, ShoppingCart, UsersRound } from 'lucide-react'
import type { LucideIcon } from 'lucide-react'
import type { Role } from '../features/auth/session-api'

interface AppModule {
  path: string
  title: string
  icon: LucideIcon
  description: string
  sellerDescription?: string
  roles: readonly Role[]
}

const bothRoles = ['ADMIN', 'VENDEDOR'] as const
export const dashboardPath = '/dashboard'
export const newSalePath = '/ventas/nueva'
export const productsPath = '/productos'
export const inventoryPath = '/inventario'
export const salesHistoryPath = '/ventas/historial'
export const usersPath = '/usuarios'

export const modules: readonly AppModule[] = [
  { path: dashboardPath, title: 'Dashboard', icon: ChartNoAxesCombined, roles: bothRoles,
    description: 'Consulta los indicadores comerciales y las alertas de stock.',
    sellerDescription: 'Consulta los indicadores de tus ventas y las alertas de stock.' },
  { path: newSalePath, title: 'Nueva venta', icon: ShoppingCart, roles: bothRoles,
    description: 'Selecciona productos y registra una venta.' },
  { path: productsPath, title: 'Productos y categorías', icon: PackageSearch, roles: bothRoles,
    description: 'Consulta y administra el catálogo de productos y categorías.',
    sellerDescription: 'Consulta los productos y categorías activos del catálogo.' },
  { path: inventoryPath, title: 'Inventario', icon: Boxes, roles: ['ADMIN'],
    description: 'Consulta existencias, entradas, ajustes y movimientos.' },
  { path: salesHistoryPath, title: 'Historial de ventas', icon: ClipboardList, roles: bothRoles,
    description: 'Consulta todas las ventas registradas y su detalle.',
    sellerDescription: 'Consulta el historial y el detalle de tus propias ventas.' },
  { path: usersPath, title: 'Usuarios', icon: UsersRound, roles: ['ADMIN'],
    description: 'Administra las cuentas y sus roles de acceso.' },
]
