import { cleanup, render, screen, waitFor } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, describe, expect, it, vi } from 'vitest'
import { App } from '@/app/App'
import { AppProviders } from '@/app/providers'
import { queryClient } from '@/app/providers/query-client'
import { useSelectedBusiness } from '../useBusiness'

/**
 * FE-001-3 사업장 등록·선택 화면이 BIZ-01·04 를 실제로 부르고 결과대로 움직이는가.
 * 서버는 fetch 스텁이다 — 판정은 서버가 하므로 "응답을 화면이 어떻게 다루는가"만 본다.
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

const empty = () => Response.json({
  content: [], page: { number: 0, size: 20, totalElements: 0, totalPages: 0, hasNext: false },
})

const twoBusinesses = () => Response.json({
  content: [
    { businessId: 'biz_01', name: '로컬카페 역삼점', role: 'OWNER', primaryStoreId: 'str_01' },
    { businessId: 'biz_02', name: '로컬카페 선릉점', role: 'MANAGER', primaryStoreId: null },
  ],
  page: { number: 0, size: 20, totalElements: 2, totalPages: 1, hasNext: false },
})

afterEach(() => {
  cleanup()
  vi.unstubAllGlobals()
  queryClient.clear()
  useSelectedBusiness.getState().clear()
  window.history.replaceState(null, '', '/')
})

describe('/#business', () => {
  it('사업장이 없으면 등록 폼부터 보여준다', async () => {
    stubFetch(empty())
    at('/#business')

    await waitFor(() => expect(screen.getByText('가게를 등록해 주세요')).toBeInTheDocument())
    expect(screen.getByLabelText('가게 이름')).toBeInTheDocument()
    expect(screen.getByLabelText('업종')).toBeInTheDocument()
    expect(screen.getByLabelText('최소 유지 희망 잔액')).toBeInTheDocument()
  })

  it('사업장이 있으면 고르는 화면이고, 고르면 연결 안내로 간다', async () => {
    stubFetch(twoBusinesses())
    const user = userEvent.setup()
    at('/#business')

    await waitFor(() => expect(screen.getByText('로컬카페 역삼점')).toBeInTheDocument())
    // 역할이 그대로 보인다 — 남의 가게를 고르는 실수를 자리에서 막는다.
    expect(screen.getByText('사장님')).toBeInTheDocument()
    expect(screen.getByText('관리자')).toBeInTheDocument()

    await user.click(screen.getByRole('button', { name: /로컬카페 선릉점/ }))

    expect(useSelectedBusiness.getState().businessId).toBe('biz_02')
    await waitFor(() => expect(window.location.hash).toBe('#guide'))
  })

  it('등록에 성공하면 BIZ-01 본문이 계약대로 나가고 연결 안내로 간다', async () => {
    const fetchMock = stubFetch(empty(), Response.json({
      businessId: 'biz_09', name: '로컬카페 역삼점', industry: 'BAKERY',
      minimumReserveAmount: 3000000, twinVersion: null, createdAt: '2026-09-13T10:00:00+09:00',
    }, { status: 201 }))
    const user = userEvent.setup()
    at('/#business')

    await waitFor(() => expect(screen.getByLabelText('가게 이름')).toBeInTheDocument())
    await user.type(screen.getByLabelText('가게 이름'), '로컬카페 역삼점')
    await user.selectOptions(screen.getByLabelText('업종'), 'BAKERY')
    await user.type(screen.getByLabelText('최소 유지 희망 잔액'), '3,000,000')
    await user.click(screen.getByRole('button', { name: /등록하고 계속하기/ }))

    await waitFor(() => expect(window.location.hash).toBe('#guide'))
    const [url, init] = fetchMock.mock.calls[1]!
    expect(url).toBe('/api/v1/businesses')
    // 금액은 원 단위 정수다 — 화면의 구분자는 값에 섞이지 않는다.
    expect(JSON.parse((init as RequestInit).body as string))
      .toEqual({ name: '로컬카페 역삼점', industry: 'BAKERY', minimumReserveAmount: 3000000 })
    expect(new Headers((init as RequestInit).headers).get('Idempotency-Key')).toMatch(/^[0-9a-f-]{36}$/)
    expect(useSelectedBusiness.getState().businessId).toBe('biz_09')
  })

  it('금액이 숫자가 아니면 서버로 보내지 않고 그 자리에 이유를 적는다', async () => {
    const fetchMock = stubFetch(empty())
    const user = userEvent.setup()
    at('/#business')

    await waitFor(() => expect(screen.getByLabelText('가게 이름')).toBeInTheDocument())
    await user.type(screen.getByLabelText('가게 이름'), '로컬카페 역삼점')
    await user.type(screen.getByLabelText('최소 유지 희망 잔액'), '삼백만')
    await user.click(screen.getByRole('button', { name: /등록하고 계속하기/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('숫자로 적어주세요')
    // 목록 조회 한 번뿐 — 생성 요청은 나가지 않았다.
    expect(fetchMock).toHaveBeenCalledTimes(1)
    expect(window.location.hash).toBe('#business')
  })

  it('서버가 필드 오류를 주면 해당 입력 아래에 그대로 보여준다', async () => {
    stubFetch(empty(), Response.json({
      code: 'VALIDATION_ERROR', message: '입력값을 확인해 주세요.', requestId: 'r',
      details: [{ field: 'name', reason: '1~50자로 적어주세요.' }],
    }, { status: 400 }))
    const user = userEvent.setup()
    at('/#business')

    await waitFor(() => expect(screen.getByLabelText('가게 이름')).toBeInTheDocument())
    await user.type(screen.getByLabelText('가게 이름'), 'x')
    await user.type(screen.getByLabelText('최소 유지 희망 잔액'), '3000000')
    await user.click(screen.getByRole('button', { name: /등록하고 계속하기/ }))

    expect(await screen.findByRole('alert')).toHaveTextContent('1~50자로 적어주세요.')
    expect(window.location.hash).toBe('#business')
    expect(useSelectedBusiness.getState().businessId).toBeNull()
  })

  it('목록이 있어도 새 가게 등록으로 넘어갈 수 있다', async () => {
    stubFetch(twoBusinesses())
    const user = userEvent.setup()
    at('/#business')

    await waitFor(() => expect(screen.getByText('로컬카페 역삼점')).toBeInTheDocument())
    await user.click(screen.getByRole('button', { name: '새 가게를 등록할게요' }))

    expect(screen.getByText('가게를 등록해 주세요')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '이미 등록한 가게 고르기' }))
    expect(screen.getByText('로컬카페 역삼점')).toBeInTheDocument()
  })
})
