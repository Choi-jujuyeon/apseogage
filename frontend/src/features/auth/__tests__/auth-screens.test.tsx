import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { App } from '@/app/App'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'
import { SESSION_STORAGE_KEY, useSession } from '../session'
import { useResetRequest } from '../useLocalAuth'

/**
 * 프로토타입 화면(LoginScreen·SignupScreen·ResetPassword)이 실제 API 를 부르고 결과대로 움직이는가.
 * 서버는 fetch 스텁이다 — 판정은 서버가 하므로 여기서는 "응답을 화면이 어떻게 다루는가"만 본다.
 */

const session = {
  accessToken: 'access-jwt', refreshToken: 'refresh-opaque', tokenType: 'Bearer', expiresIn: 1800, isNewUser: false,
  user: { userId: 'usr_01JAV7K3M2Q8XZPWY4RTBCDEFG', email: 'owner@example.com', nickname: '김사장' },
  linkedProviders: ['LOCAL'],
}

function at(url: string) {
  window.history.replaceState(null, '', url)
  return render(<AppProviders><App /></AppProviders>)
}

function stubFetch(...responses: Array<Response | Error>) {
  const fetchMock = vi.fn()
  for (const r of responses) {
    if (r instanceof Error) fetchMock.mockRejectedValueOnce(r)
    else fetchMock.mockResolvedValueOnce(r)
  }
  vi.stubGlobal('fetch', fetchMock)
  return fetchMock
}

function sentBody(fetchMock: ReturnType<typeof vi.fn>, call = 0) {
  const [url, init] = fetchMock.mock.calls[call]!
  return { url: url as string, init: init as RequestInit, body: JSON.parse((init as RequestInit).body as string) }
}

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  queryClient.clear()
  useSession.getState().clear()
  useResetRequest.getState().remember('')
  window.history.replaceState(null, '', '/')
})

describe('/#login', () => {
  it('로그인 성공 → 세션 저장(유지 켬) → 연결 안내로 이동', async () => {
    const fetchMock = stubFetch(Response.json(session))
    const user = userEvent.setup()
    at('/#login')

    await user.type(screen.getByLabelText('이메일'), 'owner@example.com')
    await user.type(screen.getByLabelText('비밀번호'), 'Example!2026')
    await user.click(screen.getByRole('button', { name: /로그인 ›/ }))

    await waitFor(() => expect(window.location.hash).toBe('#guide'))
    const { url, body } = sentBody(fetchMock)
    expect(url).toBe('/api/v1/auth/login')
    expect(body).toEqual({ email: 'owner@example.com', password: 'Example!2026' })
    expect(useSession.getState().accessToken).toBe('access-jwt')
    expect(localStorage.getItem(SESSION_STORAGE_KEY)).toContain('refresh-opaque')
  })

  it('401 은 서버 문구를 폼 아래에 그대로 보이고 화면을 떠나지 않는다', async () => {
    stubFetch(Response.json({ code: 'INVALID_CREDENTIALS', message: '이메일 또는 비밀번호가 올바르지 않습니다.', requestId: 'r' }, { status: 401 }))
    const user = userEvent.setup()
    at('/#login')

    await user.type(screen.getByLabelText('이메일'), 'owner@example.com')
    await user.type(screen.getByLabelText('비밀번호'), 'wrong')
    await user.click(screen.getByRole('button', { name: /로그인 ›/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('이메일 또는 비밀번호가 올바르지 않습니다.')
    expect(window.location.hash).toBe('#login')
    expect(useSession.getState().accessToken).toBeNull()
  })
})

describe('/#signup', () => {
  it('동의 전에는 비활성이고, 동의 후 표시 이름을 포함해 Idempotency-Key 와 함께 보낸다', async () => {
    const fetchMock = stubFetch(
      Response.json({ email: 'new@example.com', available: true, reason: null }),
      Response.json({ ...session, isNewUser: true }, { status: 201 }),
    )
    const user = userEvent.setup()
    at('/#signup')

    const submit = screen.getByRole('button', { name: /가입하고 시작하기/ })
    expect(submit).toBeDisabled()

    await user.type(screen.getByLabelText('이메일'), 'new@example.com')
    await user.tab() // blur → AUTH-01
    expect(await screen.findByText('사용할 수 있는 이메일이에요.')).toBeInTheDocument()
    await user.type(screen.getByLabelText('표시 이름'), '김사장')
    await user.type(screen.getByLabelText('비밀번호'), 'Example!2026')
    await user.type(screen.getByLabelText('비밀번호 확인'), 'Example!2026')
    await user.click(screen.getByText(/서비스 이용약관과 개인정보 처리방침에 동의해요/))
    expect(submit).toBeEnabled()
    await user.click(submit)

    await waitFor(() => expect(window.location.hash).toBe('#guide'))
    const { url, init, body } = sentBody(fetchMock, 1)
    expect(url).toBe('/api/v1/auth/signup')
    expect(new Headers(init.headers).get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/)
    expect(body).toEqual({ email: 'new@example.com', password: 'Example!2026', nickname: '김사장', termsAgreed: true })
  })

  it('비밀번호 확인이 다르면 가입 요청을 보내지 않고, 409 는 이메일 아래에 표시한다', async () => {
    const fetchMock = stubFetch(
      // 이메일 blur 의 중복 확인(AUTH-01)은 정상 호출이다. 가입(AUTH-02)만 막혀야 한다.
      Response.json({ email: 'dup@example.com', available: false, reason: 'ALREADY_REGISTERED' }),
      Response.json({ code: 'EMAIL_ALREADY_EXISTS', message: '이미 가입된 이메일입니다. 로그인하거나 계정을 연결해 주세요.', requestId: 'r' }, { status: 409 }),
    )
    const user = userEvent.setup()
    at('/#signup')

    await user.type(screen.getByLabelText('이메일'), 'dup@example.com')
    await user.type(screen.getByLabelText('표시 이름'), '김사장')
    await user.type(screen.getByLabelText('비밀번호'), 'Example!2026')
    await user.type(screen.getByLabelText('비밀번호 확인'), 'Different!2026')
    await user.click(screen.getByText(/서비스 이용약관과 개인정보 처리방침에 동의해요/))
    await user.click(screen.getByRole('button', { name: /가입하고 시작하기/ }))

    expect(await screen.findByText('두 번 입력한 비밀번호가 달라요.')).toBeInTheDocument()
    expect(fetchMock.mock.calls.map(([url]) => url)).toEqual(['/api/v1/auth/email-availability?email=dup%40example.com'])

    await user.clear(screen.getByLabelText('비밀번호 확인'))
    await user.type(screen.getByLabelText('비밀번호 확인'), 'Example!2026')
    await user.click(screen.getByRole('button', { name: /가입하고 시작하기/ }))

    expect(await screen.findByText(/이미 가입된 이메일입니다/)).toBeInTheDocument()
    expect(window.location.hash).toBe('#signup')
  })
})

describe('비밀번호 재설정', () => {
  it('/#reset 에서 요청하면 202 뒤 "메일을 보냈어요" 로 가고 요청한 이메일을 보여준다', async () => {
    const fetchMock = stubFetch(Response.json({ accepted: true, message: '계정이 존재하면 재설정 안내를 발송했습니다.' }, { status: 202 }))
    const user = userEvent.setup()
    at('/#reset')

    await user.type(screen.getByLabelText('이메일'), 'owner@example.com')
    await user.click(screen.getByRole('button', { name: /재설정 링크 받기/ }))

    await waitFor(() => expect(window.location.hash).toBe('#reset-sent'))
    expect(await screen.findByText(/owner@example.com/)).toBeInTheDocument()
    expect(sentBody(fetchMock).url).toBe('/api/v1/auth/password-reset-requests')
  })

  it('토큰이 URL 에 있으면 새 비밀번호를 보내고 204 뒤 로그인으로 간다', async () => {
    const fetchMock = stubFetch(new Response(null, { status: 204 }))
    const user = userEvent.setup()
    at('/?token=prt_abc#reset-new')

    await user.type(screen.getByLabelText('새 비밀번호'), 'NewExample!2026')
    await user.type(screen.getByLabelText('새 비밀번호 확인'), 'NewExample!2026')
    await user.click(screen.getByRole('button', { name: /비밀번호 바꾸고 로그인/ }))

    await waitFor(() => expect(window.location.hash).toBe('#login'))
    const { url, body } = sentBody(fetchMock)
    expect(url).toBe('/api/v1/auth/password-resets')
    expect(body).toEqual({ token: 'prt_abc', newPassword: 'NewExample!2026' })
  })

  it('토큰이 없으면 제출할 수 없고 링크로 들어오라고 안내한다', async () => {
    const fetchMock = stubFetch()
    at('/#reset-new')

    expect(screen.getByRole('button', { name: /비밀번호 바꾸고 로그인/ })).toBeDisabled()
    expect(screen.getByText(/링크로 들어오면 바꿀 수 있어요/)).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('만료된 토큰(410)은 서버 문구와 "다시 받기" 링크를 보여준다', async () => {
    stubFetch(Response.json({ code: 'RESET_TOKEN_EXPIRED', message: '재설정 링크가 만료되었습니다. 다시 요청해 주세요.', requestId: 'r' }, { status: 410 }))
    const user = userEvent.setup()
    at('/?token=prt_old#reset-new')

    await user.type(screen.getByLabelText('새 비밀번호'), 'NewExample!2026')
    await user.type(screen.getByLabelText('새 비밀번호 확인'), 'NewExample!2026')
    await user.click(screen.getByRole('button', { name: /비밀번호 바꾸고 로그인/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('재설정 링크가 만료되었습니다')
    expect(screen.getByText('재설정 링크 다시 받기')).toBeInTheDocument()
  })
})
