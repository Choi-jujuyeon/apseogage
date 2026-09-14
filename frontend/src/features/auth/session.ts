import { create } from 'zustand'
import { setAccessTokenProvider } from '@/shared/api'

export interface SessionUser {
  userId: string
  email: string | null
  nickname: string
}

export interface SessionTokens {
  accessToken: string
  refreshToken: string
  user: SessionUser
}

interface SessionState {
  accessToken: string | null
  refreshToken: string | null
  user: SessionUser | null
  /** @param keep "로그인 상태 유지" — 켜면 localStorage, 끄면 sessionStorage 에 refreshToken 을 둔다 */
  signIn: (tokens: SessionTokens, keep: boolean) => void
  clear: () => void
}

/** 두 저장소 중 한쪽만 쓴다. 저장할 때 다른 쪽을 지워 옛 세션이 되살아나지 않게 한다. */
export const SESSION_STORAGE_KEY = 'apseogage.session'

interface PersistedSession {
  refreshToken: string
  user: SessionUser
}

function storageOrNull(pick: () => Storage): Storage | null {
  try {
    return pick()
  } catch {
    return null // 프라이빗 모드·차단 — 세션은 메모리에만 남고 화면은 계속 간다
  }
}

function persist(session: PersistedSession, keep: boolean) {
  const target = storageOrNull(() => (keep ? window.localStorage : window.sessionStorage))
  const other = storageOrNull(() => (keep ? window.sessionStorage : window.localStorage))
  try {
    other?.removeItem(SESSION_STORAGE_KEY)
    target?.setItem(SESSION_STORAGE_KEY, JSON.stringify(session))
  } catch {
    /* 용량·차단. 메모리 세션은 이미 설정됐다. */
  }
}

function forget() {
  for (const pick of [() => window.localStorage, () => window.sessionStorage]) {
    try {
      storageOrNull(pick)?.removeItem(SESSION_STORAGE_KEY)
    } catch {
      /* ignore */
    }
  }
}

/**
 * 로그인 세션 (FR-AUTH-003).
 *
 * accessToken 은 **메모리에만** 둔다 — 30분 무상태 JWT 라 저장소에 있으면 XSS 한 번에 바로 쓸 수 있다.
 * 새로고침 뒤 복원(저장된 refreshToken → AUTH-05)은 앱 셸(FE-002)이 한다.
 */
export const useSession = create<SessionState>((set) => ({
  accessToken: null,
  refreshToken: null,
  user: null,
  signIn: (tokens, keep) => {
    persist({ refreshToken: tokens.refreshToken, user: tokens.user }, keep)
    set({ accessToken: tokens.accessToken, refreshToken: tokens.refreshToken, user: tokens.user })
  },
  clear: () => {
    forget()
    set({ accessToken: null, refreshToken: null, user: null })
  },
}))

/**
 * 보호 API 호출에 Bearer 를 싣는다. 여기가 유일한 등록 지점이다 — 화면마다 헤더를 만들면
 * 한 곳만 빠져도 "로그인이 필요합니다"(401)가 난다. 토큰은 메모리의 현재 값을 요청 순간에 읽는다.
 */
setAccessTokenProvider(() => useSession.getState().accessToken)
