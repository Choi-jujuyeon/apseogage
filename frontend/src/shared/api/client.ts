/**
 * 공통 API 클라이언트.
 *
 * 운영에서는 Nginx 가 프론트와 Edge API 를 같은 오리진에서 서빙하므로
 * 절대 URL 을 쓰지 않는다. Base URL 을 번들에 박으면 환경별 이미지가 갈라진다.
 *
 * 인증은 httpOnly Cookie 로 오간다. 토큰을 localStorage 에 두지 않는다.
 */

export const API_BASE = '/api/v1'

export interface ApiErrorBody {
  code: string
  message: string
  requestId: string
  fieldErrors?: { field: string; reason: string }[]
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

export async function apiFetch<T>(path: string, init?: RequestInit): Promise<T> {
  const res = await fetch(`${API_BASE}${path}`, {
    ...init,
    credentials: 'include', // httpOnly Cookie
    headers: { 'Content-Type': 'application/json', ...init?.headers },
  })

  if (!res.ok) {
    const body = (await res.json().catch(() => ({
      code: 'UNKNOWN',
      message: '요청을 처리하지 못했습니다.',
      requestId: '',
    }))) as ApiErrorBody
    throw new ApiError(res.status, body)
  }

  return res.json() as Promise<T>
}
