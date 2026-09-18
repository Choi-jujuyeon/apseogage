import { cleanup, render, screen, within } from '@testing-library/react'
import userEvent from '@testing-library/user-event'
import { afterEach, beforeEach, describe, expect, it, vi } from 'vitest'
import '@/entities/prototype-data'
import '@/pages'
import { prototypeWindow } from '@/shared/lib/prototype-runtime'

/**
 * S15P21A308-459 — 유형 정하기 화면의 '그 달 예상 매출'.
 *
 * <p>이 화면은 `FR-SCN-027`·`BR-046` 의 "기본 예상 월매출 × 확인한 비율" 을 사장님에게 미리
 * 보여준다. 값이 없을 때 숫자를 만들면 지어낸 목표가 되고, 빈 배열로 계산하면 `NaN` 과
 * `±Infinity` 가 화면에 나온다.
 */

const MONTHS = Array.from({ length: 12 }, (_, i) => `2026-${String(i + 1).padStart(2, '0')}`)
/** 1월 100만 ~ 12월 1200만. 평균 650만이다. */
const REVENUE = Array.from({ length: 12 }, (_, i) => (i + 1) * 100)

beforeEach(() => {
  window.scrollTo = vi.fn()
})
afterEach(cleanup)

const renderType = (props: Record<string, unknown> = {}) =>
  render(
    <prototypeWindow.SimType live value="KEEP_RESERVE" pct={30} liveMonths={MONTHS} liveReserve={0} {...props} />,
  )

/** 지키기형 카드. 최고 매출형 카드에도 같은 문구가 있어 범위를 좁힌다. */
const keepCard = () =>
  screen.getByRole('button', { name: '지키기형' }).closest('.simulation-type-card') as HTMLElement

describe('기본 예상 매출을 확인했을 때', () => {
  it('평균 목표 금액이 기본 예상 × 비율이다', () => {
    renderType({ liveRevenue: REVENUE })
    // 평균 650만 × 30% = 195만
    expect(within(keepCard()).getByText('평균 195만원')).toBeInTheDocument()
  })

  it('가장 적은 달·많은 달 금액을 문장에 넣는다', () => {
    renderType({ liveRevenue: REVENUE })
    // 100만 × 30% = 30만, 1200만 × 30% = 360만
    expect(within(keepCard()).getByText(/적은 달에는 30만원, 많은 달에는 360만원/)).toBeInTheDocument()
  })

  it('비율을 올리면 금액이 따라 바뀐다', async () => {
    const user = userEvent.setup()
    renderType({ liveRevenue: REVENUE })
    await user.click(screen.getByRole('button', { name: '남겨둘 비율 늘리기' }))
    // 35% → 평균 650만 × 35% = 227.5만 → 228만
    expect(within(keepCard()).getByText('평균 228만원')).toBeInTheDocument()
  })

  it('근거 모달이 열리고 화면과 같은 출처를 쓴다', async () => {
    const user = userEvent.setup()
    renderType({ liveRevenue: REVENUE })
    const why = screen.getByRole('button', { name: '이 금액은 어떻게 나왔나요?' })
    expect(why).toBeEnabled()
    await user.click(why)

    const dialog = screen.getByRole('dialog')
    expect(within(dialog).getByText('650만원')).toBeInTheDocument()
    expect(within(dialog).getByText('30만원 ~ 360만원')).toBeInTheDocument()
  })

  it('막대 12개와 기준 월 라벨을 그린다', () => {
    const { container } = renderType({ liveRevenue: REVENUE })
    const grids = container.querySelectorAll('span[style*="repeat(12, 1fr)"]')
    // 지키기형 카드의 첫 그리드가 막대다.
    expect(grids[0]!.children).toHaveLength(12)
    // 라벨은 원본처럼 월 숫자만 남긴다 — `2026-01` 이 아니라 `1`.
    expect(within(keepCard()).getByText('11')).toBeInTheDocument()
    expect(within(keepCard()).queryByText('2026-01')).not.toBeInTheDocument()
  })
})

describe('기본 예상을 확인하지 못했을 때 숫자를 만들지 않는다 (FR-TWIN-008)', () => {
  it('평균 자리에 자료 부족을 표시한다', () => {
    renderType({ liveRevenue: null })
    expect(within(keepCard()).getByText('자료 부족')).toBeInTheDocument()
  })

  it('금액 대신 사유를 문장으로 말한다', () => {
    renderType({ liveRevenue: null })
    expect(
      within(keepCard()).getByText(/기본 예상 매출 또는 최소 유지 잔액을 아직 확인하지 못해/),
    ).toBeInTheDocument()
  })

  it('빈 차트 자리에 사유를 둔다 — 범례만 남기지 않는다', () => {
    const { container } = renderType({ liveRevenue: null })
    expect(
      within(keepCard()).getByText(/기본 예상 매출과 최소 유지 잔액을 확인하면 달마다 남길 돈을 그래프로/),
    ).toBeInTheDocument()
    // 가리킬 대상이 없는 범례는 지운다.
    expect(within(keepCard()).queryByText('남겨둘 돈')).not.toBeInTheDocument()
    expect(keepCard().querySelectorAll('span[style*="repeat(12, 1fr)"]')).toHaveLength(0)
    // 최고 매출형 카드도 같은 규칙을 따른다.
    expect(container.querySelectorAll('span[style*="repeat(12, 1fr)"]')).toHaveLength(0)
  })

  it('근거 모달을 열 수 없다 — 설명할 근거가 없다', () => {
    renderType({ liveRevenue: null })
    expect(screen.getByRole('button', { name: '이 금액은 어떻게 나왔나요?' })).toBeDisabled()
  })

  it('NaN·Infinity·0원이 화면 어디에도 없다', () => {
    const { container } = renderType({ liveRevenue: null })
    const text = container.textContent ?? ''
    expect(text).not.toMatch(/NaN|Infinity/)
    expect(text).not.toMatch(/0만원/)
  })

  it('유형 선택과 다음 단계 진행은 그대로 쓸 수 있다', async () => {
    const user = userEvent.setup()
    const onNext = vi.fn()
    renderType({ liveRevenue: null, onNext })
    await user.click(screen.getByRole('button', { name: '최고 매출형' }))
    await user.click(screen.getByRole('button', { name: /카드 배치하러 가기/ }))
    expect(onNext).toHaveBeenCalledWith('MAX_REVENUE', 30)
  })
})

describe('프로토타입 경로는 원본 그대로다', () => {
  it('라이브가 아니면 기존 예시 매출로 그린다', () => {
    render(<prototypeWindow.SimType value="KEEP_RESERVE" pct={30} />)
    // SALES_M 평균 1290만 × 30% = 387만 — 원본 화면의 값이다.
    expect(within(keepCard()).getByText('평균 387만원')).toBeInTheDocument()
    expect(screen.getByRole('button', { name: '이 금액은 어떻게 나왔나요?' })).toBeEnabled()
  })
})

it('최소 유지 잔액과 매출 비율 중 큰 금액을 월별 목표로 표시한다', () => {
  renderType({ liveRevenue: Array(12).fill(1000), liveReserve: 500 })
  expect(within(keepCard()).getByText('평균 500만원')).toBeInTheDocument()
})

it('최소 유지 잔액을 모르면 0으로 대체하지 않는다', () => {
  renderType({ liveRevenue: REVENUE, liveReserve: null })
  expect(within(keepCard()).getByText('자료 부족')).toBeInTheDocument()
  expect(screen.getByRole('button', { name: '이 금액은 어떻게 나왔나요?' })).toBeDisabled()
})

it('각 월에 최소 잔액을 적용한 뒤 평균을 계산한다', () => {
  renderType({ liveRevenue: [...Array(6).fill(100), ...Array(6).fill(1000)], liveReserve: 200 })
  expect(within(keepCard()).getByText('평균 250만원')).toBeInTheDocument()
})
