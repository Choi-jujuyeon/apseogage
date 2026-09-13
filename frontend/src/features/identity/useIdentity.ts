import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query'
import { identityApi, type IdentitiesResponse, type IdentityItem } from './api'

const KEY = ['auth', 'identities']

/** AUTH-11 연결된 로그인 수단 조회 (FR-AUTH-011). */
export function useIdentities() {
  return useQuery({ queryKey: KEY, queryFn: () => identityApi.list() })
}

export interface UnlinkInput {
  authIdentityId: string
  /** 현재 비밀번호. 값은 이 요청에만 쓰이고 어디에도 남기지 않는다 (NFR-008). */
  password: string
}

/**
 * AUTH-12 로그인 수단 해제.
 *
 * 성공하면 목록만 다시 읽는다. **세션을 임의로 끊지 않는다** — 응답에 새 토큰이 없고
 * (AUTH-10 과 다르다) 지금 쓰는 수단을 해제했을 때 세션이 어떻게 되는지 계약이 정하지
 * 않았다. 정해지지 않은 것을 화면이 먼저 결정하지 않는다.
 */
export function useUnlinkIdentity() {
  const queryClient = useQueryClient()
  return useMutation({
    mutationFn: ({ authIdentityId, password }: UnlinkInput) =>
      identityApi.unlink(authIdentityId, { type: 'PASSWORD', password }),
    onSuccess: () => queryClient.invalidateQueries({ queryKey: KEY }),
  })
}

/**
 * 이 수단을 해제할 수 있는가. **화면 안내일 뿐 판정은 서버가 한다** — 여기서 막지 못한
 * 경우도 서버가 409·401 로 거절한다.
 *
 * @param identities 현재 연결된 수단 전체
 */
export function unlinkBlockedReason(identities: readonly IdentityItem[]): string | null {
  // 마지막 하나를 떼면 들어올 방법이 없어진다 (AUTH-12 · LAST_IDENTITY_NOT_REMOVABLE).
  if (identities.length <= 1) return '마지막 로그인 수단이라 해제할 수 없어요.'
  // 재인증을 비밀번호로 한다. 비밀번호가 없는 계정은 그 방법을 쓸 수 없다.
  if (!identities.some((i) => i.provider === 'LOCAL')) {
    return '해제하려면 비밀번호 확인이 필요해요. 먼저 이메일 로그인을 연결해 주세요.'
  }
  return null
}

/** 본인인증 줄의 표시값. 인증 *일시*는 AUTH-11 이 주지 않으므로 날짜를 지어내지 않는다. */
export function verificationLabel(data: IdentitiesResponse | undefined): {
  value: string
  tone: 'ok' | undefined
  note: string
} {
  if (!data) return { value: '', tone: undefined, note: '불러오는 중이에요.' }
  return data.identityVerified
    ? { value: '확인됨', tone: 'ok', note: '휴대폰 본인인증을 마쳤어요.' }
    : { value: '미완료', tone: undefined, note: '아직 본인인증을 하지 않았어요.' }
}
