import { act, renderHook, waitFor } from '@testing-library/react'
import { describe, expect, it, vi } from 'vitest'
import type { CardImpactEffect, CardImpactResult, CardSummarizer } from '../impactApi'
import { useCardImpact } from '../useCardImpact'

const context = { businessId: 'biz_1', storeId: 'store_1' }

const effect = (value: number): CardImpactEffect => ({
  effectRole: 'BUTTERFLY',
  effectType: 'REVENUE_RATE_CHANGE',
  enabled: true,
  inputMode: 'DIRECT',
  value,
  valueUnit: 'RATE',
  direction: 'INCREASE',
  valueOperation: 'DELTA',
  rateBasis: 'BASELINE_REVENUE',
  recurrence: 'NONE',
  startOffsetMonths: 2,
  durationMonths: 6,
})

const answer = (over: Partial<CardImpactResult> = {}): CardImpactResult => ({
  available: true,
  summary: '6개월간 매출이 늘어나는 계획입니다.',
  limitations: [],
  ...over,
})

const base = { context, card: '직원 채용', effects: [effect(0.1)], months: ['2026-10'] }

const render = (props: Partial<Parameters<typeof useCardImpact>[0]> = {}) =>
  renderHook((p: Parameters<typeof useCardImpact>[0]) => useCardImpact(p), {
    initialProps: { ...base, ...props },
  })

describe('부를 수 있는지 이유를 구분한다', () => {
  it('문맥이 없으면 NO_CONTEXT 다', () => {
    expect(render({ context: null }).result.current.reason).toBe('NO_CONTEXT')
  })

  it('확정한 효과가 없으면 NO_EFFECTS 다 — 설명할 입력이 없다', () => {
    expect(render({ effects: [] }).result.current.reason).toBe('NO_EFFECTS')
  })

  it('둘 다 갖춰지면 READY 다', () => {
    expect(render().result.current.reason).toBe('READY')
  })
})

describe('확정 입력을 그대로 보낸다', () => {
  it('제목·효과·실행 월을 계약 모양으로 넘긴다', async () => {
    const summarizer = vi.fn<CardSummarizer>(async () => answer())
    const { result } = render({ summarizer })
    await act(async () => { await result.current.request() })
    expect(summarizer.mock.lastCall?.[0]).toMatchObject({
      title: '직원 채용',
      scheduleMode: 'USER_SELECTED',
      executionMonths: ['2026-10'],
      allowedMonths: [],
    })
    expect(summarizer.mock.lastCall?.[0].effects).toEqual([effect(0.1)])
  })

  it('실행 월을 모르면 빈 배열로 보낸다 — 월을 지어내지 않는다', async () => {
    const summarizer = vi.fn<CardSummarizer>(async () => answer())
    const { result } = render({ summarizer, months: [] })
    await act(async () => { await result.current.request() })
    expect(summarizer.mock.lastCall?.[0].executionMonths).toEqual([])
  })
})

describe('응답을 상태로 옮긴다', () => {
  it('요약을 받으면 AVAILABLE 이다', async () => {
    const summarizer: CardSummarizer = async () => answer()
    const { result } = render({ summarizer })
    await act(async () => { await result.current.request() })
    expect(result.current.state.status).toBe('AVAILABLE')
    expect(result.current.state.summary).toContain('6개월')
  })

  it('호출이 실패해도 UNAVAILABLE 로 끝난다 — 흐름을 막지 않는다 (FR-AI-013)', async () => {
    const summarizer: CardSummarizer = async () => null
    const { result } = render({ summarizer })
    await act(async () => { await result.current.request() })
    expect(result.current.state.status).toBe('UNAVAILABLE')
    expect(result.current.state.summary).toBeNull()
  })
})

describe('입력이 바뀌면 STALE 이다 (FR-SCN-016)', () => {
  it('비율을 고치면 STALE 로 내리고 문장은 남긴다', async () => {
    const summarizer: CardSummarizer = async () => answer()
    const { result, rerender } = render({ summarizer })
    await act(async () => { await result.current.request() })
    expect(result.current.state.status).toBe('AVAILABLE')

    rerender({ ...base, summarizer, effects: [effect(0.2)] })
    await waitFor(() => expect(result.current.state.status).toBe('STALE'))
    expect(result.current.state.summary).toContain('6개월')
  })

  it('같은 입력으로 다시 그리면 그대로다', async () => {
    const summarizer: CardSummarizer = async () => answer()
    const { result, rerender } = render({ summarizer })
    await act(async () => { await result.current.request() })
    rerender({ ...base, summarizer, effects: [effect(0.1)] })
    expect(result.current.state.status).toBe('AVAILABLE')
  })
})

describe('늦은 응답을 버린다', () => {
  it('두 번째 요청이 끝난 뒤 도착한 첫 응답은 반영하지 않는다', async () => {
    let releaseFirst: (value: CardImpactResult) => void = () => {}
    const first = new Promise<CardImpactResult>((resolve) => { releaseFirst = resolve })
    const summarizer = vi
      .fn<CardSummarizer>()
      .mockImplementationOnce(() => first)
      .mockImplementationOnce(async () => answer({ summary: '두 번째' }))

    const { result } = render({ summarizer })
    act(() => { void result.current.request() })
    await act(async () => { await result.current.request() })
    expect(result.current.state.summary).toBe('두 번째')

    await act(async () => {
      releaseFirst(answer({ summary: '첫 번째' }))
      await first
    })
    expect(result.current.state.summary).toBe('두 번째')
  })
})

describe('매장이 바뀌면 이전 요약은 내 것이 아니다', () => {
  it('다른 매장으로 바뀌면 요약을 비운다', async () => {
    const summarizer: CardSummarizer = async () => answer()
    const { result, rerender } = render({ summarizer })
    await act(async () => { await result.current.request() })
    expect(result.current.state.status).toBe('AVAILABLE')

    rerender({ ...base, summarizer, context: { ...context, storeId: 'store_2' } })
    await waitFor(() => expect(result.current.state.status).toBe('IDLE'))
    expect(result.current.state.summary).toBeNull()
  })

  it('진행 중이던 이전 매장 요청은 끊어 반영하지 않는다', async () => {
    let release: (value: CardImpactResult) => void = () => {}
    const slow = new Promise<CardImpactResult>((resolve) => { release = resolve })
    const summarizer = vi.fn<CardSummarizer>().mockImplementation(() => slow)

    const { result, rerender } = render({ summarizer })
    act(() => { void result.current.request() })
    expect(result.current.state.status).toBe('REQUESTING')

    rerender({ ...base, summarizer, context: { ...context, businessId: 'biz_2' } })
    await waitFor(() => expect(result.current.state.status).toBe('IDLE'))

    await act(async () => { release(answer({ summary: '이전 매장' })); await slow })
    expect(result.current.state.summary).toBeNull()
  })
})
