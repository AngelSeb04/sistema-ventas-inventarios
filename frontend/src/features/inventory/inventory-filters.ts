import { useSearchParams } from 'react-router'

export const pageSize = 10

export function readId(raw: string | null) {
  const value = Number(raw)
  return Number.isSafeInteger(value) && value > 0 ? value : undefined
}

export function readSort(raw: string | null, fields: Record<string, string>, fallback: string) {
  const [field, direction] = (raw ?? fallback).split(',')
  return Object.hasOwn(fields, field) && (direction === 'asc' || direction === 'desc') ? `${field},${direction}` : fallback
}

export function useInventoryFilters() {
  const [params, setParams] = useSearchParams()
  const rawPage = readId(params.get('page')) ?? 0
  const page = rawPage <= Math.floor(2147483647 / pageSize) ? rawPage : 0

  function change(key: string, value: string, replace = false) {
    setParams(previous => {
      const next = new URLSearchParams(previous)
      if (key !== 'page') next.delete('page')
      if (value) next.set(key, value)
      else next.delete(key)
      return next
    }, { replace })
  }

  return { params, page, change, changePage: (next: number) => change('page', next ? String(next) : '') }
}
