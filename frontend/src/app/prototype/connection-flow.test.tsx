import { cleanup, render, screen } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import { PrototypeV7App } from './PrototypeV7App'

afterEach(() => {
  cleanup()
  vi.restoreAllMocks()
  window.location.hash = ''
})
beforeEach(() => {
  window.scrollTo = vi.fn()
})

describe('연결 시연 화면의 안내와 복귀', () => {
  it('금융 기술 정보 대신 조회 목적과 최대 3년 수집을 안내한다', () => {
    window.location.hash = 'connect-fin'
    render(<PrototypeV7App />)
    expect(
      screen.getByText(/POS·계좌·카드는 시연 화면이에요/),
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
    await user.click(screen.getByRole('button', { name: /분석 화면 미리보기/ }))
    expect(
      screen.getByRole('heading', { name: '분석 과정을 미리 확인해 보세요' }),
    ).toBeInTheDocument()
    expect(screen.queryByRole('progressbar')).not.toBeInTheDocument()
    await user.click(screen.getByRole('button', { name: '연결 대상 수정' }))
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
