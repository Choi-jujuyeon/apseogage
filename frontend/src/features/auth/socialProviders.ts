/**
 * 소셜 로그인 제공자 설정 (AUTH-04 · FE-001-2).
 *
 * **`client_id` 는 비밀이 아니다.** OAuth2 Authorization Code Flow 에서 브라우저 주소창에
 * 그대로 실려 나가도록 설계된 공개값이다. `client_secret` 은 여기 오지 않는다 — 인가 코드와
 * 토큰을 바꾸는 것은 Auth 서비스이고 프론트는 인가 코드만 넘긴다 (CLAUDE.md §9).
 *
 * **제공자를 코드로 특별 취급하지 않는다.** 필수 값이 하나라도 비면 그 버튼은 비활성이다.
 * 토스는 OAuth 규격이 아직 확보되지 않아 지금 비어 있고(`application.yml` 의
 * `apseogage.social.providers.TOSS` 도 같은 상태다), 값이 채워지면 **코드 변경 없이** 켜진다.
 */

export type SocialProvider = 'KAKAO' | 'TOSS'

export interface SocialProviderConfig {
  /** 사용자를 보낼 제공자 인증 페이지 */
  authorizeUri: string
  clientId: string
  /** 제공자가 인가 코드를 돌려줄 주소. AUTH-04 요청 본문에도 같은 값을 보낸다 */
  redirectUri: string
}

const env = import.meta.env

export const SOCIAL_PROVIDERS: Record<SocialProvider, SocialProviderConfig> = {
  KAKAO: {
    // 카카오 공개 문서 기준값. `application.yml` 이 token-uri 를 같은 방식으로 다룬다.
    authorizeUri: env.VITE_KAKAO_AUTHORIZE_URI || 'https://kauth.kakao.com/oauth/authorize',
    clientId: env.VITE_KAKAO_CLIENT_ID || '',
    redirectUri: env.VITE_KAKAO_REDIRECT_URI || '',
  },
  TOSS: {
    // 토스 규격을 아직 확인하지 못했다. 확인하지 못한 URL 을 기본값으로 박으면 그 값이
    // 사실인 것처럼 남는다 — 값을 아는 사람이 `.env` 로 채운다.
    authorizeUri: env.VITE_TOSS_AUTHORIZE_URI || '',
    clientId: env.VITE_TOSS_CLIENT_ID || '',
    redirectUri: env.VITE_TOSS_REDIRECT_URI || '',
  },
}

export const PROVIDER_LABELS: Record<SocialProvider, string> = {
  KAKAO: '카카오',
  TOSS: '토스',
}

/** 이 제공자로 로그인을 시작할 수 있는가. 하나라도 비면 버튼은 비활성이다. */
export function socialEnabled(provider: SocialProvider): boolean {
  const c = SOCIAL_PROVIDERS[provider]
  return !!(c.authorizeUri && c.clientId && c.redirectUri)
}

/**
 * 지금 주소가 소셜 콜백 자리인가.
 *
 * 판정 기준을 상수로 따로 두지 않고 **설정된 `redirectUri` 의 경로**와 대조한다. 두 곳에
 * 적으면 언젠가 어긋나고, 어긋나면 제공자가 돌려보낸 인가 코드를 아무도 줍지 않는다.
 *
 * OAuth 리다이렉트 주소에는 `#fragment` 를 쓸 수 없어(제공자가 보내주지 않는다) 이 앱의
 * 해시 라우팅과 달리 **경로**로 판정한다.
 */
export function isSocialCallbackPath(pathname: string): boolean {
  return Object.values(SOCIAL_PROVIDERS).some((c) => {
    if (!c.redirectUri) return false
    try {
      return new URL(c.redirectUri).pathname === pathname
    } catch {
      return false // 설정이 URL 모양이 아니다. 그 제공자는 어차피 비활성이다
    }
  })
}
