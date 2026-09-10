/**
 * 공통 API 클라이언트.
 *
 * 운영에서는 Nginx 가 프론트와 Edge API 를 같은 오리진에서 서빙하므로
 * 절대 URL 을 쓰지 않는다. Base URL 을 번들에 박으면 환경별 이미지가 갈라진다.
 *
 * 보호 API의 Bearer 헤더는 인증 세션에서 전달한다. Cookie 전송만으로 인증됐다고 보지 않는다.
 * 토큰을 이 클라이언트에서 저장하거나 임의로 재발급하지 않는다.
 */

export const API_BASE = '/api/v1'

export interface ApiErrorBody {
  code: string
  message: string
  requestId: string
  details?: { field: string; reason: string; value?: unknown }[]
  fieldErrors?: { field: string; reason: string }[]
}

export interface ApiResponse<T> {
  data: T
  status: number
  headers: Headers
}

export class ApiError extends Error {
  // tsconfig 의 erasableSyntaxOnly 때문에 생성자 파라미터 프로퍼티를 쓸 수 없다.
  // 필드를 명시적으로 선언한다.
  readonly status: number
  readonly body: ApiErrorBody

  constructor(status: number, body: ApiErrorBody) {
    super(body.message)
    this.name = 'ApiError'
    this.status = status
    this.body = body
  }
}

export async function apiFetchResponse<T>(path: string, init?: RequestInit): Promise<ApiResponse<T>> {
  const headers = new Headers(init?.headers)
  if (init?.body != null && !headers.has('Content-Type')) {
    headers.set('Content-Type', 'application/json')
  }
  const res = await fetch(`${API_BASE}${path}`, {
    ...init,
    credentials: 'include',
    headers,
  })

  if (!res.ok) {
    const raw: unknown = await res.json().catch(() => null)
    const body: ApiErrorBody = raw && typeof raw === 'object'
      && 'code' in raw && typeof raw.code === 'string'
      && 'message' in raw && typeof raw.message === 'string'
      ? {
        ...raw,
        code: raw.code,
        message: raw.message,
        requestId: 'requestId' in raw && typeof raw.requestId === 'string'
          ? raw.requestId : res.headers.get('X-Request-Id') ?? '',
      }
      : {
        code: 'UNKNOWN',
        message: '요청을 처리하지 못했습니다.',
        requestId: res.headers.get('X-Request-Id') ?? '',
      }
    throw new ApiError(res.status, body)
  }

  const data = res.status === 204 ? undefined : await res.json()
  return { data: data as T, status: res.status, headers: res.headers }
}

export async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  return (await apiFetchResponse<T>(path, init)).data
}
