import { apiRequest } from '../../api/client'
import type { Role } from '../auth/session-api'

export interface UserAccount {
  id: number
  username: string
  role: Role
  active: boolean
  createdAt: string
}

export function createUser(username: string, password: string, role: Role) {
  return apiRequest<UserAccount>('/api/users', { method: 'POST', body: { username, password, role } })
}

export function updateUser(id: number, username: string, role: Role) {
  return apiRequest<UserAccount>(`/api/users/${id}`, { method: 'PUT', body: { username, role } })
}

export function setUserActive(id: number, active: boolean) {
  return apiRequest<UserAccount>(`/api/users/${id}/status`, { method: 'PATCH', body: { active } })
}
