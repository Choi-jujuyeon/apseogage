import { apiFetch, type components } from '@/shared/api'

/**
 * 자체 인증 API 호출 (AUTH-01·02·03·13·14).
 *
 * 타입은 Gateway OpenAPI 에서 생성된 `schema.d.ts` 를 그대로 쓴다. 손으로 DTO 를 만들면
 * contract job 이 잡아내는 드리프트를 여기서 다시 만든다.
 */
type Schemas = components['schemas']

export type LoginRequest = Schemas['LoginRequest']
export type LoginResponse = Schemas['LoginResponse']
export type SignupRequest = Schemas['SignupRequest']
export type SignupResponse = Schemas['SignupResponse']
export type EmailAvailabilityResponse = Schemas['EmailAvailabilityResponse']
export type PasswordResetConfirmRequest = Schemas['PasswordResetConfirmRequest']

function json(body: unknown, headers?: Record<string, string>): RequestInit {
  return { method: 'POST', body: JSON.stringify(body), headers }
}

export const authApi = {
  emailAvailability: (email: string) =>
    apiFetch<EmailAvailabilityResponse>(`/auth/email-availability?email=${encodeURIComponent(email)}`),

  /** 같은 시도의 재전송은 같은 키여야 계정이 둘 생기지 않는다 — 키 수명은 호출자가 관리한다. */
  signup: (body: SignupRequest, idempotencyKey: string) =>
    apiFetch<SignupResponse>('/auth/signup', json(body, { 'Idempotency-Key': idempotencyKey })),

  login: (body: LoginRequest) => apiFetch<LoginResponse>('/auth/login', json(body)),

  /** 계정이 있든 없든 202 다. 응답 본문으로 가입 여부를 알 수 없고, 알려고 하지도 않는다. */
  requestPasswordReset: (email: string) => apiFetch<unknown>('/auth/password-reset-requests', json({ email })),

  /** 204. 성공하면 그 계정의 기존 세션이 모두 끊긴다. */
  confirmPasswordReset: (body: PasswordResetConfirmRequest) =>
    apiFetch<void>('/auth/password-resets', json(body)),
}
