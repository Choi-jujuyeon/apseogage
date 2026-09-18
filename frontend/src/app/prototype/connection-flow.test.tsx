import { cleanup, render as renderUI, screen, waitFor } from '@testing-library/react'
import { QueryClient, QueryClientProvider } from '@tanstack/react-query'
import type { ReactElement } from 'react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { useSession } from '@/features/auth/session'
import { useSelectedBusiness } from '@/features/business'
import { PrototypeV7App } from './PrototypeV7App'

const render = (ui: ReactElement) => renderUI(<QueryClientProvider client={new QueryClient({ defaultOptions: { queries: { retry: false }, mutations: { retry: false } } })}>{ui}</QueryClientProvider>)

afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
  vi.unstubAllGlobals()
  useSession.getState().clear()
  useSelectedBusiness.getState().clear()
  sessionStorage.clear()
  window.location.hash = ''
})
beforeEach(() => {
  window.scrollTo = vi.fn()
})

describe('연결 시연 화면의 안내와 복귀', () => {
  it('계좌 선택 자리는 공개 API 목록을 표시하고 예시 계좌로 대체하지 않는다', async () => {
    useSelectedBusiness.getState().select('biz_account')
    vi.stubGlobal('fetch', vi.fn(async (url: string) => {
      if (url.endsWith('/data-sources')) return new Response(JSON.stringify({ sources: [] }), { status: 200 })
      if (url.endsWith('/bank-accounts?provider=SSAFY_FINANCE')) return new Response(JSON.stringify({ accounts: [
        { accountId: 'opaque-account', bankName: '실제조회은행', accountNumberMasked: '110-***-89', accountType: 'CHECKING', balance: 1234, connected: false },
      ] }), { status: 200 })
      throw new Error(url)
    }))
    window.location.hash = 'connect-bank'
    render(<PrototypeV7App />)
    expect(await screen.findByRole('checkbox', { name: /실제조회은행/ })).toBeInTheDocument()
    expect(screen.queryByText(/8,320,000|24,000,000|2026.08.28 14:04/)).not.toBeInTheDocument()
    expect(screen.getByRole('button', { name: /1원 인증 시작/ })).toBeDisabled()
  })
  it('금융 기술 정보 대신 조회 목적과 최대 3년 수집을 안내한다', () => {
    window.location.hash = 'connect-fin'
    render(<PrototypeV7App />)
    expect(
      screen.getByText(/POS·카드는 시연 화면이며/),
    ).toBeInTheDocument()
    expect(screen.getByText('가게에서 쓰는 계좌와 카드를 골라볼까요?')).toBeInTheDocument()
    expect(screen.getByText(/최대 3년/)).toBeInTheDocument()
    expect(screen.queryByText(/기관코드|사용자 인증키|발급 대기/)).not.toBeInTheDocument()
  })

  it('카드 건너뜀과 배달 건너뜀을 구별하고 분석 화면 왕복 시 선택을 보존한다', async () => {
    window.location.hash = 'connect-card'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(
      await screen.findByRole('button', { name: /신한카드 \*\*\*\*3391/ }, { timeout: 2500 }),
    )
    await user.click(screen.getByRole('button', { name: /KB국민카드 \*\*\*\*7742/ }))
    await user.click(screen.getByRole('button', { name: /카드 없이 넘어가기/ }))
    await user.click(screen.getByRole('button', { name: /배달 정산 없이 넘어가기/ }))
    expect(screen.getByText('연결할 항목을 확인해 주세요')).toBeInTheDocument()
    const skipped = screen.getAllByText('건너뜀')
    expect(skipped.length).toBeGreaterThanOrEqual(2)
    expect(screen.queryByText('연결이 모두 끝났어요')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: /저장된 자료 분석하기/ }))
    expect(
      screen.getByRole('heading', { name: '저장된 가게 자료를 분석할 준비를 해요' }),
    ).toBeInTheDocument()
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '연결 화면으로 가기' }))
    expect(screen.getByText('카드 연결 안 함')).toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '연결 대상 수정' }))
    expect(screen.getByText('토스 POS 연결 방법을 확인해 보세요')).toBeInTheDocument()
  })

  it('실제 파일에서 읽지 않은 건수·기간·금액을 만들어 표시하지 않는다', async () => {
    window.location.hash = 'connect-delivery'
    const user = userEvent.setup()
    const { container } = render(<PrototypeV7App />)
    const input = container.querySelector<HTMLInputElement>('input[type=file]')!
    await user.upload(input, new File(['date,amount'], '정산.csv', { type: 'text/csv' }))
    expect(await screen.findByText('정산.csv')).toBeInTheDocument()
    expect(screen.getByText('현재 쿠팡이츠 XLSX 양식만 저장할 수 있어요. 이 파일은 지원하지 않아요.')).toBeInTheDocument()
    expect(screen.queryByText(/정산 48건|3,180,000/)).not.toBeInTheDocument()
  })

  it('기존 POS 패널 안에서 표준 CSV fallback을 제공하고 외부 연결이나 분석 준비로 표시하지 않는다', async () => {
    window.location.hash = 'connect'
    const user = userEvent.setup()
    const { container } = render(<PrototypeV7App />)
    await user.click(screen.getByRole('button', { name: 'POS 표준 CSV 파일로 가져오기' }))
    const input = screen.getByLabelText('POS 표준 CSV 파일 선택')
    await user.upload(input, new File(['salesDate,amount'], 'pos.csv', { type: 'text/csv' }))
    expect(await screen.findByText('pos.csv')).toBeInTheDocument()
    expect(screen.getByText(/POS 표준 CSV만 지원/)).toBeInTheDocument()
    expect(screen.getAllByText(/외부 POS 연결과 현금흐름 분석 완료를 뜻하지 않아요/).length).toBeGreaterThanOrEqual(1)
    expect(screen.getByText(/필수 열: 영업일자·결제수단·총매출금액·주문건수/)).toBeInTheDocument()
    expect(screen.getByText(/상품별 내역은 제공하지 않아요/)).toBeInTheDocument()
    expect(screen.queryByText(/POS 연결 완료|분석 준비 완료/)).not.toBeInTheDocument()
    expect(container.querySelector('input[accept=".csv"]')).toBe(input)
  })

  it('저장 전 검증에서 알 수 없는 열과 중복 후보를 실제 행에 보여준다', async () => {
    useSession.getState().signIn({ accessToken: 'test-token', refreshToken: 'test-refresh', user: { userId: 'usr_real', email: null, nickname: 'test' } }, false)
    useSelectedBusiness.getState().select('biz_real')
    const requests: string[] = []
    vi.stubGlobal('fetch', vi.fn(async (path: string) => {
      requests.push(path)
      if (path.endsWith('/businesses')) return Response.json({ content: [{ businessId: 'biz_real', primaryStoreId: 'str_real', name: '우리 가게', role: 'OWNER' }] })
      if (path.endsWith('/validate')) return Response.json({
        validationId: 'val_review', importType: 'POS_STANDARD', fileName: 'pos.csv', totalRows: 2, validRows: 2, errorRows: 0,
        columnCheck: { missingColumns: [], unknownColumns: ['memo', 'manager'] }, errors: [],
        duplicateCheck: { duplicatedRows: 1, crossFileIdentityVerified: false }, expiresAt: '2099-01-01T00:00:00Z',
      })
      throw new Error(path)
    }))
    window.location.hash = 'connect'
    const user = userEvent.setup()
    render(<PrototypeV7App />)
    await user.click(screen.getByRole('button', { name: 'POS 표준 CSV 파일로 가져오기' }))
    await user.upload(screen.getByLabelText('POS 표준 CSV 파일 선택'), new File(['rows'], 'pos.csv', { type: 'text/csv' }))
    const submit = screen.getByRole('button', { name: /POS 파일 확인하고 저장하기/ })
    await waitFor(() => expect(submit).toBeEnabled())
    await user.click(submit)
    expect(await screen.findByText('알 수 없는 열: memo · manager')).toBeInTheDocument()
    expect(screen.getByText('정상 2행에는 중복 후보 1행이 포함돼요. 저장할 때 제외될 수 있어요.')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '안내 확인 후 저장' })).toBeInTheDocument()
    expect(requests.some(path => path.endsWith('/imports'))).toBe(false)
  })

  it.each([true, false])('코드 복사 성공 여부를 정직하게 안내한다: %s', async (success) => {
    window.location.hash = 'connect'
    const user = userEvent.setup()
    vi.spyOn(navigator.clipboard, 'writeText').mockImplementation(async () => {
      if (!success) throw new Error('blocked')
    })
    render(<PrototypeV7App />)
    await user.click(screen.getByRole('button', { name: '코드 복사' }))
    expect(screen.queryByText(/이 코드를 넣으면 연결이 끝나요|위 코드 넣으면 연결 완료/)).not.toBeInTheDocument()
    expect(
      await screen.findByText(
        success
          ? '예시 코드를 복사했어요.'
          : '복사하지 못했어요. 코드를 직접 선택해 복사해 주세요.',
      ),
    ).toBeInTheDocument()
  })
})
