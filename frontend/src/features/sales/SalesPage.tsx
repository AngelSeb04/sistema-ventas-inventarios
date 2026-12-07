import { useCallback, useEffect, useRef, useState } from 'react'
import { ShoppingCart } from 'lucide-react'
import { Link } from 'react-router'
import { ApiError, apiRequest } from '../../api/client'
import { useApiQuery } from '../../api/useApiQuery'
import { useApiWrite } from '../../api/useApiWrite'
import { salesHistoryPath } from '../../app/modules'
import { Button } from '../../components/ui/Button'
import { Dialog } from '../../components/ui/Dialog'
import { Feedback } from '../../components/ui/Feedback'
import { toCents } from '../../lib/money'
import { useAuth } from '../auth/auth-context'
import type { Category, Page, Product } from '../catalog/catalog-api'
import { SaleCartPanel } from './SaleCartPanel'
import { SaleCatalog } from './SaleCatalog'
import { ReviewSale, SaleReceipt } from './SaleSummary'
import type { SaleReview } from './SaleSummary'
import { canSell, maxSaleCents, quantityError, readQuantity } from './sale-cart'
import type { CartLine } from './sale-cart'
import { isDefinitiveRejection, registerSale } from './sales-api'
import type { ConfirmedSale } from './sales-api'
import { useSaleGuard } from './useSaleGuard'

const pageSize = 8
const staleProductCodes = ['INACTIVE_PRODUCT', 'INSUFFICIENT_STOCK', 'PRODUCT_NOT_FOUND']

export function SalesPage({ userId }: { userId: number }) {
  const { revalidateSession } = useAuth()
  const [search, setSearch] = useState('')
  const [category, setCategory] = useState<Category>()
  const [page, setPage] = useState(0)
  const [lines, setLines] = useState<CartLine[]>([])
  const [review, setReview] = useState<SaleReview>()
  const [receipt, setReceipt] = useState<{ sale: ConfirmedSale; estimated: SaleReview }>()
  const [acknowledging, setAcknowledging] = useState<string | null>(null)
  const [syncing, setSyncing] = useState(false)
  const [syncProblem, setSyncProblem] = useState<string>()
  const syncRequest = useRef<AbortController | null>(null)
  const receiptHeading = useRef<HTMLDivElement>(null)
  const discardResolvedCart = useCallback(() => {
    setLines([])
    setReview(undefined)
    setSyncProblem(undefined)
  }, [])
  const guard = useSaleGuard(userId, discardResolvedCart)
  const write = useApiWrite()

  const updateVisibleCartProducts = useCallback((response: Page<Product>) => {
    setLines(previous => {
      if (!previous.length) return previous
      const products = new Map(response.items.map(product => [product.id, product]))
      return previous.map(line => ({ ...line, product: products.get(line.product.id) ?? line.product }))
    })
  }, [])

  const query = new URLSearchParams({ active: 'true', sort: 'name,asc', size: String(pageSize), page: String(page) })
  if (search.trim()) query.set('search', search.trim())
  if (category) query.set('categoryId', String(category.id))
  const { result, refresh } = useApiQuery<Page<Product>>(`/api/products?${query}`, 250, updateVisibleCartProducts)
  const maxPage = result.status === 'ready' ? Math.max(0, Math.ceil(result.data.totalElements / pageSize) - 1) : page
  const units = lines.reduce((sum, line) => sum + (readQuantity(line.quantity) ?? 0), 0)
  const total = lines.some(line => quantityError(line))
    ? undefined : lines.reduce((sum, line) => sum + toCents(line.product.unitPrice) * BigInt(readQuantity(line.quantity) ?? 0), 0n)
  const maxExceeded = total !== undefined && total > maxSaleCents

  useEffect(() => () => syncRequest.current?.abort(), [])

  useEffect(() => {
    if (page <= maxPage) return
    const timer = window.setTimeout(() => setPage(maxPage), 0)
    return () => window.clearTimeout(timer)
  }, [page, maxPage])

  useEffect(() => {
    if (receipt) receiptHeading.current?.focus()
  }, [receipt])

  useEffect(() => {
    if (receipt) return
    const desktop = window.matchMedia('(min-width: 64rem) and (min-height: 36rem)')
    const restoreWorkspace = (event: MediaQueryListEvent) => {
      if (event.matches) window.scrollTo(0, 0)
    }
    desktop.addEventListener('change', restoreWorkspace)
    return () => desktop.removeEventListener('change', restoreWorkspace)
  }, [receipt])

  function add(product: Product) {
    if (guard.blocked || write.busy || syncing || !canSell(product)) return
    setLines(previous => {
      const current = previous.find(line => line.product.id === product.id)
      if (!current) return [...previous, { product, quantity: '1' }]
      const quantity = readQuantity(current.quantity)
      if (quantity === undefined || quantity >= product.stockQuantity) return previous
      return previous.map(line => line.product.id === product.id ? { product, quantity: String(quantity + 1) } : line)
    })
  }

  function update(id: number, quantity: string) {
    if (guard.blocked || write.busy || syncing) return
    setLines(previous => previous.map(line => line.product.id === id ? { ...line, quantity } : line))
  }

  async function syncCart() {
    syncRequest.current?.abort()
    const request = new AbortController()
    syncRequest.current = request
    setSyncing(true)
    setSyncProblem(undefined)
    refresh()
    try {
      const updated = await Promise.all(lines.map(async line => {
        try {
          return await apiRequest<Product>(`/api/products/${line.product.id}`, { signal: request.signal })
        } catch (error) {
          if (error instanceof ApiError && error.status === 404) {
            return { ...line.product, active: false, stockQuantity: 0 }
          }
          throw error
        }
      }))
      if (!request.signal.aborted) {
        setLines(previous => previous.map(line => ({
          ...line, product: updated.find(product => product.id === line.product.id) ?? line.product,
        })))
      }
    } catch (error) {
      if (request.signal.aborted) return
      if (error instanceof ApiError && error.kind === 'session') revalidateSession()
      setSyncProblem('No se pudo actualizar la disponibilidad del carrito.')
    } finally {
      if (!request.signal.aborted) setSyncing(false)
    }
  }

  function startReview() {
    if (guard.blocked || write.busy || syncing || lines.length === 0 || total === undefined || maxExceeded) return
    write.clearFeedback()
    setReview({ total, items: lines.map(line => ({
      productId: line.product.id, name: line.product.name, sku: line.product.sku,
      unitPrice: line.product.unitPrice, quantity: readQuantity(line.quantity) ?? 0,
    })) })
  }

  function backToCart() {
    if (write.busy) return
    if (write.failure?.code && staleProductCodes.includes(write.failure.code)) void syncCart()
    write.clearFeedback()
    setReview(undefined)
  }

  function confirm() {
    if (!review || write.busy || write.failure || total === undefined || maxExceeded || !guard.begin()) return
    void write.submit(() => registerSale(review.items), sale => {
      guard.settle(true)
      setReceipt({ sale, estimated: review })
      setReview(undefined)
      setLines([])
      refresh()
    }, error => {
      const definitive = isDefinitiveRejection(error)
      guard.settle(definitive)
      if (!definitive) setReview(undefined)
    })
  }

  return (
    <div className={`flex min-w-0 flex-col gap-3 ${receipt ? '' : 'sale-workbench'}`}>
      <header className="flex flex-wrap items-end justify-between gap-3">
        <div>
          <h1 className="page-title">Nueva venta</h1>
          <p className="mt-1 text-sm leading-relaxed text-slate-600">Selecciona productos, revisa el importe estimado y confirma la venta.</p>
        </div>
        {!receipt && lines.length > 0 && <div className="lg:hidden">
          <a className="button button-secondary" href="#carrito">
            <ShoppingCart size={17} aria-hidden="true" /> Ir al carrito
          </a>
        </div>}
      </header>
      {receipt ? (
        <div ref={receiptHeading} tabIndex={-1}>
          <SaleReceipt sale={receipt.sale} estimated={receipt.estimated} again={() => setReceipt(undefined)} />
        </div>
      ) : <>
        {guard.blocked && !write.busy && (
          <div className="grid gap-3 rounded-2xl border border-slate-200 bg-white p-4 shadow-sm sm:p-5">
            <Feedback message="El resultado de la última venta está pendiente de verificación. Consulta el historial de ventas antes de repetir la operación." />
            <div className="flex flex-wrap gap-2">
              <Link to={salesHistoryPath} className="button button-secondary">Ver historial de ventas</Link>
              <Button onClick={() => setAcknowledging(guard.marker)}>Ya revisé las ventas</Button>
            </div>
          </div>
        )}
        <div className="sale-panels grid min-w-0 gap-3 lg:grid-cols-[minmax(0,1.18fr)_minmax(0,1fr)]">
          <SaleCatalog result={page > maxPage ? { status: 'loading' } : result} retry={refresh} page={page} changePage={setPage}
            category={category} selectCategory={value => { setCategory(value); setPage(0) }}
            search={search} setSearch={value => { setSearch(value); setPage(0) }}
            lines={lines} add={add} disabled={guard.blocked || write.busy || syncing} />
          <SaleCartPanel lines={lines} total={total} units={units} update={update}
            remove={id => setLines(previous => previous.filter(line => line.product.id !== id))}
            empty={() => { setLines([]); setSyncProblem(undefined) }} review={startReview}
            blocked={guard.blocked || write.busy} syncing={syncing} notice={syncProblem}
            retrySync={syncProblem ? () => { void syncCart() } : undefined} maxExceeded={maxExceeded} />
        </div>
      </>}
      {review && (
        <ReviewSale sale={review} busy={write.busy} blocked={guard.blocked}
          error={write.message ?? (total === undefined || maxExceeded ? 'Cambió la disponibilidad o el importe del carrito. Revísalo antes de confirmar.' : undefined)}
          back={backToCart} confirm={confirm} />
      )}
      {acknowledging && (
        <Dialog title="Resolver venta pendiente" close={() => setAcknowledging(null)} busy={false}>
          <p className="text-sm leading-relaxed text-slate-700">
            Si la venta aparece en tus registros, ya quedó confirmada. El carrito se vaciará para evitar que repitas el mismo envío.
          </p>
          <div className="mt-5 flex flex-wrap justify-end gap-2">
            <Button variant="secondary" onClick={() => setAcknowledging(null)}>Cancelar</Button>
            <Button onClick={() => {
              if (guard.acknowledge(acknowledging)) {
                discardResolvedCart()
                write.clearFeedback()
                refresh()
              }
              setAcknowledging(null)
            }}>Confirmar revisión</Button>
          </div>
        </Dialog>
      )}
    </div>
  )
}
