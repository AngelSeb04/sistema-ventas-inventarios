export type ApiPath = `/api/${string}`

interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE'
  body?: URLSearchParams | Record<string, unknown> | string
  signal?: AbortSignal
  expectedStatus?: number
}

type ErrorKind = 'connection' | 'validation' | 'credentials' | 'session' | 'csrf' | 'permission' | 'http'

export class ApiError extends Error {
  constructor(
    readonly kind: ErrorKind,
    message: string,
    readonly status?: number,
    readonly code?: string,
    readonly fieldErrors: Readonly<Record<string, string>> = {},
  ) {
    super(message)
    this.name = 'ApiError'
  }
}

interface CsrfResponse {
  headerName: string
  token: string
}

let csrfRequest: Promise<CsrfResponse> | undefined

export function clearCsrf(): void {
  csrfRequest = undefined
}

export function getCsrf(): Promise<CsrfResponse> {
  if (csrfRequest) return csrfRequest

  const pending = requestJson<CsrfResponse>('/api/auth/csrf', 'GET', new Headers())
    .catch((error: unknown) => {
      if (csrfRequest === pending) clearCsrf()
      throw error
    })
  csrfRequest = pending
  return pending
}

export async function apiRequest<T>(path: ApiPath, options: RequestOptions = {}): Promise<T> {
  const { method = 'GET', body, signal, expectedStatus } = options
  const headers = new Headers()

  if (method !== 'GET') {
    const { headerName, token } = await getCsrf()
    headers.set(headerName, token)
  }

  if (body instanceof URLSearchParams) {
    return requestJson<T>(path, method, headers, body, signal, expectedStatus)
  }
  if (body !== undefined) headers.set('Content-Type', 'application/json')
  return requestJson<T>(path, method, headers, typeof body === 'string' ? body : JSON.stringify(body), signal, expectedStatus)
}

async function requestJson<T>(
  path: ApiPath,
  method: NonNullable<RequestOptions['method']>,
  headers: Headers,
  body?: BodyInit,
  signal?: AbortSignal,
  expectedStatus?: number,
): Promise<T> {
  headers.set('Accept', 'application/json')
  const timeout = AbortSignal.timeout(8000)
  const requestSignal = signal ? AbortSignal.any([signal, timeout]) : timeout
  let response: Response
  try {
    response = await fetch(path, {
      method, headers, body, signal: requestSignal, credentials: 'same-origin', cache: 'no-store',
    })
  } catch (error) {
    if (signal?.aborted) throw error
    throw new ApiError('connection', 'No pudimos comunicarnos con el servidor. Revisa tu conexión e inténtalo de nuevo.')
  }

  const isJson = response.headers.get('Content-Type')?.toLowerCase().includes('json')
  let payload: unknown
  if (isJson) {
    try {
      payload = await response.json()
    } catch (error) {
      if (signal?.aborted) throw error
      throw new ApiError('connection', 'La respuesta del servidor se interrumpió. Inténtalo de nuevo.', response.status)
    }
  }

  if (!response.ok) throw responseError(response.status, payload)
  if (expectedStatus !== undefined && response.status !== expectedStatus) {
    throw new ApiError('connection', 'El servidor devolvió una respuesta inesperada.', response.status)
  }
  if (!isJson) throw new ApiError('connection', 'El servidor devolvió una respuesta inesperada.', response.status)
  return payload as T
}

function responseError(status: number, body: unknown): ApiError {
  const payload = typeof body === 'object' && body !== null ? body : {}
  const code = 'code' in payload && typeof payload.code === 'string' ? payload.code : undefined
  const message = 'message' in payload && typeof payload.message === 'string' ? payload.message : undefined
  const rawFields = 'fieldErrors' in payload ? payload.fieldErrors : null
  const fields = typeof rawFields === 'object' && rawFields !== null
    ? Object.fromEntries(Object.entries(rawFields).filter((entry): entry is [string, string] => typeof entry[1] === 'string'))
    : {}

  if (status === 401) {
    return code === 'INVALID_CREDENTIALS'
      ? new ApiError('credentials', 'El usuario o la contraseña son incorrectos.', status, code)
      : new ApiError('session', 'Tu sesión terminó. Vuelve a iniciar sesión.', status, code)
  }
  if (status === 403) {
    return code === 'INVALID_CSRF'
      ? new ApiError('csrf', 'No se pudo validar la solicitud. Inténtalo de nuevo.', status, code)
      : new ApiError('permission', 'Tu cuenta no tiene permiso para realizar esta operación.', status, code)
  }
  if (status === 400) {
    return new ApiError('validation', message ?? 'Revisa los datos de la solicitud.', status, code, fields)
  }
  if (status >= 500 && body === undefined) {
    return new ApiError('connection', 'No pudimos comunicarnos con el servidor. Inténtalo de nuevo.', status)
  }
  return new ApiError('http', message ?? 'No se pudo completar la solicitud.', status, code)
}
