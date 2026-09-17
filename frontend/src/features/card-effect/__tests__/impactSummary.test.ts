import { describe, expect, it } from 'vitest'
import type { RippleCardInput, RippleSideInput } from '../effectForm'
import type { CardImpactResult } from '../impactApi'
import {
  IDLE_IMPACT,
  beginImpact,
  impactEffects,
  impactKey,
  invalidateImpact,
  resolveImpact,
} from '../impactSummary'

const side = (o: Partial<RippleSideInput> = {}): RippleSideInput => ({
  pct: 10,
  from: 2,
  to: 7,
  has: true,
  ...o,
})

const card = (o: Partial<RippleCardInput> = {}): RippleCardInput => ({
  on: true,
  up: side(),
  down: side({ pct: 4 }),
  ...o,
})

const direct = {
  effectType: 'ONE_TIME_EXPENSE',
  direction: 'INCREASE',
  valueUnit: 'KRW',
  value: 1_000_000,
  recurrence: 'NONE',
  startOffsetMonths: 0,
  durationMonths: 1,
}

describe('확정 입력만 싣는다 (BR-035 · FR-AI-004)', () => {
  it('확정된 두 쪽이 나비효과로 실리고 비율은 분수다', () => {
    const effects = impactEffects('직원 채용', card())
    expect(effects).toHaveLength(2)
    expect(effects[0]).toMatchObject({
      effectRole: 'BUTTERFLY', effectType: 'REVENUE_RATE_CHANGE',
      value: 0.1, valueUnit: 'RATE', rateBasis: 'BASELINE_REVENUE',
      startOffsetMonths: 2, durationMonths: 6,
    })
    expect(effects[1]).toMatchObject({
      effectType: 'EXPENSE_RATE_CHANGE', value: 0.04, rateBasis: 'BASELINE_OPERATING_EXPENSE',
    })
  })

  it('미입력 효과는 싣지 않는다 — 설명할 값이 없다', () => {
    const effects = impactEffects('직원 채용', card({ up: side({ pct: null }) }))
    expect(effects.map((e) => e.effectType)).toEqual(['EXPENSE_RATE_CHANGE'])
  })

  it('0 으로 확정한 효과는 싣지 않는다 — 적용할 효과가 없다', () => {
    const effects = impactEffects('직원 채용', card({ up: side({ pct: 0 }) }))
    expect(effects.map((e) => e.effectType)).toEqual(['EXPENSE_RATE_CHANGE'])
  })

  it('효과가 없는 쪽은 싣지 않는다', () => {
    const effects = impactEffects('가격 인상', card({ down: side({ has: false }) }))
    expect(effects.map((e) => e.effectType)).toEqual(['REVENUE_RATE_CHANGE'])
  })

  it('끈 카드의 나비효과는 싣지 않는다 (FR-SCN-020)', () => {
    expect(impactEffects('직원 채용', card({ on: false }))).toEqual([])
  })

  it('기간이 없는 효과는 검증기에서 걸러 싣지 않는다', () => {
    const effects = impactEffects('직원 채용', card({ up: side({ from: null, to: null }) }))
    expect(effects.map((e) => e.effectType)).toEqual(['EXPENSE_RATE_CHANGE'])
  })
})

describe('직접 효과는 사장님이 넣은 금액이 있을 때만', () => {
  it('금액이 있으면 DIRECT 로 먼저 싣는다', () => {
    const effects = impactEffects('직원 채용', card(), direct)
    expect(effects[0]).toMatchObject({ effectRole: 'DIRECT', value: 1_000_000, valueUnit: 'KRW' })
    expect(effects).toHaveLength(3)
  })

  it('금액이 없으면 직접 효과를 만들지 않는다 — 데모 상수를 설명시키지 않는다', () => {
    const effects = impactEffects('직원 채용', card(), { ...direct, value: null })
    expect(effects.every((e) => e.effectRole === 'BUTTERFLY')).toBe(true)
  })

  it('확정한 것이 하나도 없으면 빈 목록이다 — 호출자가 부르지 않는다', () => {
    expect(impactEffects('직원 채용', card({ on: false }), { ...direct, value: null })).toEqual([])
  })
})

const answer = (over: Partial<CardImpactResult> = {}): CardImpactResult => ({
  available: true,
  summary: '선택한 실행 월부터 6개월간 매출이 늘어나는 계획입니다.',
  limitations: ['직접 입력 효과 설명이며 금융 예측 결과가 아닙니다.'],
  ...over,
})

const key = impactKey('직원 채용', impactEffects('직원 채용', card()), ['2026-10'])

describe('상태 전이', () => {
  it('요청이 끝나면 문장과 한계를 담는다', () => {
    const done = resolveImpact(beginImpact(IDLE_IMPACT, key, 1), 1, answer())
    expect(done.status).toBe('AVAILABLE')
    expect(done.summary).toContain('6개월')
    expect(done.limitations).toHaveLength(1)
  })

  it('호출 실패도 서버 UNAVAILABLE 도 같게 다룬다 — 계약에 갈래가 하나다', () => {
    const begun = beginImpact(IDLE_IMPACT, key, 1)
    expect(resolveImpact(begun, 1, null).status).toBe('UNAVAILABLE')
    expect(resolveImpact(begun, 1, answer({ available: false })).status).toBe('UNAVAILABLE')
  })

  it('입력과 어긋나 문장을 버린 응답은 UNAVAILABLE 이다', () => {
    const begun = beginImpact(IDLE_IMPACT, key, 1)
    expect(resolveImpact(begun, 1, answer({ summary: null })).status).toBe('UNAVAILABLE')
  })

  it('다른 requestId 의 응답은 버린다', () => {
    const begun = beginImpact(IDLE_IMPACT, key, 2)
    expect(resolveImpact(begun, 1, answer())).toBe(begun)
  })

  it('요청 중이 아니면 반영하지 않는다', () => {
    const done = resolveImpact(beginImpact(IDLE_IMPACT, key, 1), 1, answer())
    expect(resolveImpact(done, 1, answer({ summary: '다른 문장' }))).toBe(done)
  })
})

describe('입력이 바뀌면 STALE 이다 (FR-SCN-016)', () => {
  it('문장을 지우지 않고 남긴다', () => {
    const done = resolveImpact(beginImpact(IDLE_IMPACT, key, 1), 1, answer())
    const stale = invalidateImpact(done, impactKey('직원 채용', [], ['2026-10']))
    expect(stale.status).toBe('STALE')
    expect(stale.summary).toBe(done.summary)
  })

  it('실행 월만 달라져도 STALE 이다', () => {
    const done = resolveImpact(beginImpact(IDLE_IMPACT, key, 1), 1, answer())
    const moved = impactKey('직원 채용', impactEffects('직원 채용', card()), ['2026-11'])
    expect(invalidateImpact(done, moved).status).toBe('STALE')
  })

  it('같은 입력이면 그대로 둔다', () => {
    const done = resolveImpact(beginImpact(IDLE_IMPACT, key, 1), 1, answer())
    const same = impactKey('직원 채용', impactEffects('직원 채용', card()), ['2026-10'])
    expect(invalidateImpact(done, same)).toBe(done)
  })

  it('한 번도 요청하지 않았으면 STALE 로 만들지 않는다', () => {
    expect(invalidateImpact(IDLE_IMPACT, key)).toBe(IDLE_IMPACT)
  })
})
