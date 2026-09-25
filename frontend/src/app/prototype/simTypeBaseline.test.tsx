import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/entities/prototype-data'
import '@/pages'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'

/**
 * S15P21A308-459 → Spec 2026-09-25 (V8_20260924) — 유형 정하기 화면.
 *
 * <p>이 파일은 원래 화면이 기본 예상 매출로 월별 목표 금액을 계산해 그리던 동작을
 * 검증했다. `FR-SCN-027` · `BR-046` 의 V8 개정으로 유보 목표는 **기준 순현금흐름**
 * (잠금·직접 선택 카드 반영, 자동 배치 카드 제외)으로 바뀌었고 FE 는 이 값을 다시 만들
 * 수 없다. 그래서 3단계는 비율과 식만 보여주고 금액은 4단계 Engine 값으로 넘긴다
 * (Spec 2026-09-25 §핵심 설계 2). 이 파일은 그 새 계약 — **비율은 유형 카드 밖 공통
 * 영역 하나뿐이고, 두 유형 모두 같은 비율을 쓴다** — 을 검증한다.
 */

beforeEach(() => {
  window.scrollTo = vi.fn()
})
afterEach(cleanup)

const renderType = (props: Record<string, unknown> = {}) =>
  render(<prototypeWindow.SimType value="KEEP_RESERVE" pct={30} {...props} />)

const keepCard = () =>
  screen.getByRole('button', { name: '지키기형' }).closest('.simulation-type-card') as HTMLElement
const maxCard = () =>
  screen.getByRole('button', { name: '최고 매출형' }).closest('.simulation-type-card') as HTMLElement

describe('비율은 유형 카드 밖 공통 영역에 하나뿐이다 (FR-SCN-027 · BR-046 V8)', () => {
  it('남겨둘 비율 조절기가 화면 전체에 하나이고, 어느 유형 카드 안에도 없다', () => {
    renderType()
    expect(screen.getAllByRole('button', { name: '남겨둘 비율 늘리기' })).toHaveLength(1)
    expect(
      within(keepCard()).queryByRole('button', { name: '남겨둘 비율 늘리기' }),
    ).not.toBeInTheDocument()
    expect(
      within(maxCard()).queryByRole('button', { name: '남겨둘 비율 늘리기' }),
    ).not.toBeInTheDocument()
  })

  it('공통 영역 안내 문구가 기준 순현금흐름 × 비율 식을 말한다', () => {
    renderType({ pct: 35 })
    expect(
      screen.getByText(/그 달 기준 순현금흐름\(들어온 돈 − 나간 돈\)의 35%를 남기는 것을 목표로 해요\./),
    ).toBeInTheDocument()
    expect(
      screen.getByText(/두 유형 모두 이 비율을 써요\. 달마다 얼마인지는 카드 배치 화면에서 계산해 보여드려요\./),
    ).toBeInTheDocument()
  })

  it('비율을 올려도 최고 매출형 선택은 그대로다 — 조절기가 유형을 바꾸지 않는다', async () => {
    const user = userEvent.setup()
    const onNext = vi.fn()
    renderType({ value: 'MAX_REVENUE', onNext })
    await user.click(screen.getByRole('button', { name: '최고 매출형' }))
    await user.click(screen.getByRole('button', { name: '남겨둘 비율 늘리기' }))
    expect(screen.getByRole('button', { name: '최고 매출형' })).toHaveAttribute(
      'aria-pressed',
      'true',
    )
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(onNext).toHaveBeenCalledWith('MAX_REVENUE', 35)
  })

  it('조절기 하한에서 감소가 비활성이다', () => {
    renderType({ pct: 10 })
    expect(screen.getByRole('button', { name: '남겨둘 비율 줄이기' })).toBeDisabled()
  })

  it('조절기 상한에서 증가가 비활성이다', () => {
    renderType({ pct: 70 })
    expect(screen.getByRole('button', { name: '남겨둘 비율 늘리기' })).toBeDisabled()
  })
})

describe('두 유형 카드는 같은 구조다 (V8 — 금액은 4단계 Engine 값으로 넘긴다)', () => {
  it('부제가 두 기준을 함께 찾는다고 말한다', () => {
    renderType()
    expect(
      screen.getByText(/두 기준으로 모두 찾아보고, 고른 쪽을 먼저 추천해 드려요\./),
    ).toBeInTheDocument()
  })

  it('지키기형 카드는 "남길 돈"을, 최고 매출형 카드는 "매출"을 먼저 보여준다', () => {
    renderType()
    expect(within(keepCard()).getByText('남길 돈')).toBeInTheDocument()
    expect(within(maxCard()).getByText('매출')).toBeInTheDocument()
    expect(within(keepCard()).getByText(/이 유형이 먼저 보는 것/)).toBeInTheDocument()
    expect(within(maxCard()).getByText(/이 유형이 먼저 보는 것/)).toBeInTheDocument()
  })

  it('최고 매출형 본문이 남길 돈 미달도 함께 보여준다고 말한다', () => {
    renderType()
    expect(
      within(maxCard()).getByText(/남길 돈에 얼마나 모자라는지도 함께 보여드려요\./),
    ).toBeInTheDocument()
  })
})

describe('FE 가 계산한 금액을 더는 보여주지 않는다 (Spec 2026-09-25 §핵심 설계 2)', () => {
  it('만원·자료 부족·근거 대화상자·삭제한 문구가 화면 어디에도 없다', () => {
    const { container } = renderType()
    expect(screen.queryByText(/만원/)).not.toBeInTheDocument()
    expect(screen.queryByText('자료 부족')).not.toBeInTheDocument()
    expect(screen.queryByText('남길 돈은 정하지 않아요')).not.toBeInTheDocument()
    expect(screen.queryByRole('button', { name: '이 금액은 어떻게 나왔나요?' })).not.toBeInTheDocument()
    expect(screen.queryByRole('dialog')).not.toBeInTheDocument()
    const text = container.textContent ?? ''
    expect(text).not.toMatch(/NaN|Infinity/)
  })

  it('두 카드의 12칸 막대는 숫자 없는 예시 그림이고 보조기기에는 숨긴다', () => {
    renderType()
    for (const card of [keepCard(), maxCard()]) {
      const chart = card.querySelector('span[style*="repeat(12, 1fr)"]')!
      expect(chart.children).toHaveLength(12)
      const figure = chart.closest('[aria-hidden="true"]')!
      expect(figure).toHaveTextContent('예시 그림')
      expect(figure.textContent).not.toMatch(/\d/)
    }
  })
})
