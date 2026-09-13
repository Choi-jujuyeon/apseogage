import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { App } from '@/app/App'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'
import { useSession } from '@/features/auth'
import { browserIdentityVerifier, setIdentityVerifier, type VerificationOutcome } from '../portone'

/**
 * FE-023 가입 직후 본인인증 화면 (`#verify`). 사업장을 만들기 **전**에 중복 계정을 합칠
 * 기회를 준다. 실제 PortOne 창은 자동화할 수 없어 SDK 경계를 갈아끼운다.
 */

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

const started = () => Response.json({
  identityVerificationId: 'iv_01', storeId: 'store-x', channelKey: 'channel-key-x',
  status: 'READY', expiresAt: '2026-09-13T22:00:00+09:00',
}, { status: 201 })
const verifiedLinkable = () => Response.json({
  identityVerificationId: 'iv_01', status: 'VERIFIED', linkable: true,
  linkCandidate: { userId: 'usr_other', maskedEmail: 'oth***@example.com', providers: ['KAKAO'] },
  linkExpiresAt: '2026-09-13T21:10:00+09:00',
})
const verifiedAlone = () => Response.json({
  identityVerificationId: 'iv_01', status: 'VERIFIED', linkable: false, linkCandidate: null,
  linkExpiresAt: '2026-09-13T21:10:00+09:00',
})
const linked = () => Response.json({
  userId: 'usr_other', linkedProvider: 'LOCAL', identities: [],
  accessToken: 'new-access', refreshToken: 'new-refresh', linkedAt: '2026-09-13T21:01:00+09:00',
})

function verifierReturning(outcome: VerificationOutcome) {
  setIdentityVerifier(vi.fn(async () => outcome))
}

beforeEach(() => {
  useSession.getState().signIn(
    { accessToken: 'old-access', refreshToken: 'old-refresh', user: { userId: 'usr_me', email: 'me@example.com', nickname: '김사장' } },
    true,
  )
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  setIdentityVerifier(browserIdentityVerifier)
  queryClient.clear()
  useSession.getState().clear()
  window.history.replaceState(null, '', '/')
})

describe('/#verify 가입 직후 본인인증', () => {
  it('처음에는 본인인증 버튼과 건너뛰기만 있고 서버를 부르지 않는다', async () => {
    const fetchMock = stubFetch()
    at('/#verify')

    expect(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ })).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '나중에 할게요' })).toBeInTheDocument()
    expect(fetchMock).not.toHaveBeenCalled()
  })

  it('건너뛰면 사업장 등록으로 간다 — 중복 계정을 남기는 건 사용자의 선택이다', async () => {
    stubFetch()
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: '나중에 할게요' }))
    await waitFor(() => expect(window.location.hash).toBe('#business'))
  })

  it('합칠 계정이 없으면 완료 화면을 보이고 계속하기로 사업장 등록에 간다', async () => {
    stubFetch(started(), verifiedAlone())
    verifierReturning({ done: true })
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))
    expect(await screen.findByText('본인인증을 마쳤어요')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /계속하기/ }))
    await waitFor(() => expect(window.location.hash).toBe('#business'))
  })

  it('같은 사람의 계정을 찾으면 동의 전에는 합치기가 눌리지 않는다 (FR-AUTH-009)', async () => {
    const fetchMock = stubFetch(started(), verifiedLinkable())
    verifierReturning({ done: true })
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))
    expect(await screen.findByText('같은 분이 만든 계정을 찾았어요')).toBeInTheDocument()
    expect(screen.getByText(/oth\*\*\*@example\.com/)).toBeInTheDocument()
    expect(screen.getByRole('button', { name: /계정 합치고 계속하기/ })).toBeDisabled()
    expect(fetchMock).toHaveBeenCalledTimes(2)
  })

  it('동의하고 합치면 AUTH-10 → 새 토큰으로 세션 교체 → 사업장 등록으로 간다', async () => {
    const fetchMock = stubFetch(started(), verifiedLinkable(), linked())
    verifierReturning({ done: true })
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))
    await screen.findByText('같은 분이 만든 계정을 찾았어요')
    await user.click(screen.getByText(/두 계정을 하나로 합치는 데 동의해요/))
    await user.click(screen.getByRole('button', { name: /계정 합치고 계속하기/ }))

    await waitFor(() => expect(window.location.hash).toBe('#business'))
    expect(useSession.getState().accessToken).toBe('new-access')
    const [url, init] = fetchMock.mock.calls[2]!
    expect(url).toBe('/api/v1/auth/identities/link')
    expect(JSON.parse((init as RequestInit).body as string))
      .toEqual({ identityVerificationId: 'iv_01', targetUserId: 'usr_other', consent: true })
  })

  it('합치지 않고 따로 쓰기를 고르면 연결 없이 사업장 등록으로 간다', async () => {
    const fetchMock = stubFetch(started(), verifiedLinkable())
    verifierReturning({ done: true })
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))
    await screen.findByText('같은 분이 만든 계정을 찾았어요')
    await user.click(screen.getByRole('button', { name: '합치지 않고 따로 쓸게요' }))

    await waitFor(() => expect(window.location.hash).toBe('#business'))
    // 다음 화면(BusinessOnboard)이 목록을 조회하므로 횟수가 아니라 "연결이 나가지 않았다"를 본다.
    const urls = fetchMock.mock.calls.map(([url]) => url as string)
    expect(urls).not.toContain('/api/v1/auth/identities/link')
    expect(useSession.getState().accessToken).toBe('old-access')
  })

  it('창을 닫으면 그 자리에 취소 문구를 보이고 서버 검증은 부르지 않는다', async () => {
    const fetchMock = stubFetch(started())
    verifierReturning({ done: false, reason: 'CANCELLED' })
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))
    expect(await screen.findByRole('alert')).toHaveTextContent('본인인증을 취소했어요')
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(window.location.hash).toBe('#verify')
  })
})

describe('/#verify 모달·로딩', () => {
  it('인증 중에는 3D 장면이 있는 닫을 수 없는 모달이 뜨고, 뒤 화면은 남아 있다', async () => {
    let release!: (o: VerificationOutcome) => void
    stubFetch(started(), verifiedAlone())
    setIdentityVerifier(() => new Promise<VerificationOutcome>((r) => { release = r }))
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))

    const dialog = await screen.findByRole('dialog', { name: '본인인증을 진행하고 있어요' })
    expect(dialog).toBeInTheDocument()
    expect(screen.getByRole('status')).toHaveTextContent('열린 인증 창에서')
    // 뒤 화면(1번)은 그대로다 — 모달이 그 위에 떠 있다.
    expect(screen.getByText('본인인증을 해주세요')).toBeInTheDocument()

    release({ done: true })
    await screen.findByRole('dialog', { name: '본인인증을 마쳤어요' })
  })

  it('합칠 계정을 찾으면 1번 화면 위에 모달로 뜬다', async () => {
    stubFetch(started(), verifiedLinkable())
    verifierReturning({ done: true })
    const user = userEvent.setup()
    at('/#verify')

    await user.click(await screen.findByRole('button', { name: /휴대폰 본인인증하기/ }))

    const dialog = await screen.findByRole('dialog', { name: '같은 분이 만든 계정을 찾았어요' })
    expect(dialog).toBeInTheDocument()
    expect(screen.getByText('본인인증을 해주세요')).toBeInTheDocument()
  })
})
