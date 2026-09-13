import { apiFetch, type components } from '@/shared/api'

/**
 * 연결된 로그인 수단 API 호출 (AUTH-11·12).
 *
 * 타입은 Gateway OpenAPI 에서 생성된 `schema.d.ts` 를 그대로 쓴다. 손으로 DTO 를 만들면
 * contract job 이 잡아내는 드리프트를 여기서 다시 만든다 — `features/auth/api.ts` 와 같은 이유다.
 *
 * **연결(AUTH-10)은 여기 없다.** 그쪽은 AUTH-09 에서 `VERIFIED` 된 본인인증 식별자를 요구하고,
 * 그 식별자를 받으려면 PortOne 브라우저 SDK 의 `storeId`·`channelKey` 가 있어야 한다.
 */
type Schemas = components['schemas']

export type IdentitiesResponse = Schemas['IdentitiesResponse']
export type IdentityItem = Schemas['IdentityItem']
export type IdentityUnlinkResponse = Schemas['IdentityUnlinkResponse']
export type Reauth = Schemas['Reauth']

export type Provider = IdentityItem['provider']

export const PROVIDER_LABELS: Record<Provider, string> = {
  LOCAL: '이메일',
  KAKAO: '카카오',
  TOSS: '토스',
}

export const identityApi = {
  /** AUTH-11. 해제된 수단은 목록에서 사라지므로 돌아오는 항목은 모두 `ACTIVE` 다. */
  list: () => apiFetch<IdentitiesResponse>('/auth/identities'),

  /**
   * AUTH-12. `DELETE` 지만 재인증 본문이 있다 — 재인증 없이는 `401 REAUTH_REQUIRED` 다.
   * 마지막 남은 수단은 서버가 `409 LAST_IDENTITY_NOT_REMOVABLE` 로 막는다.
   */
  unlink: (authIdentityId: string, reauth: Reauth) =>
    apiFetch<IdentityUnlinkResponse>(`/auth/identities/${encodeURIComponent(authIdentityId)}`, {
      method: 'DELETE',
      body: JSON.stringify({ reauth }),
    }),
}
