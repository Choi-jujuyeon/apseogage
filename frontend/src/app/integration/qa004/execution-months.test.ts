/**
 * QA-004 통합 검증 ② — 비연속 실행 월과 나비효과 기간.
 *
 * 인수 기준 (Jira `S15P21A308-275` 3번):
 * "10월·1월 시작, 회차 2개월이면 반복비는 10·11·1·2월만 반영된다.
 *  FIRST_EXECUTION 1개월 뒤·3개월 나비효과는 11~1월 한 번이며 통째 이동 시 함께 이동한다."
 *
 * <h2>계약이 4개 월을 싣는다는 뜻이 아니다</h2>
 * `executionMonths` 는 **회차 시작 월**이고 기간은 `runDurationMonths` 가 진다 (`BR-047`).
 * 10·11·1·2월은 그 둘에서 파생되는 결과다. 그래서 이 파일은 계약 값과 **파생된 적용 월**을
 * 함께 대조한다 — 둘 중 하나만 보면 "10~1월 네 회차" 같은 오독을 잡지 못한다.
 *
 * 앱 화면에서 조립되는 같은 경로는 `src/app/prototype/card09Request.test.tsx` 가 본다.
 * 여기서는 그 위에 **인수 기준의 숫자**를 얹는다.
 */
import { describe, expect, it } from 'vitest'
import {
  MONTH_SLOTS,
  executionSchedule,
  executionStartIndexes,
} from '@/features/scenario-draft/executionSchedule'
import { impactEffects, impactRequest } from '@/features/card-effect/impactSummary'
import type { RippleCardInput } from '@/features/card-effect/effectForm'
import { isRippleConfirmed, rippleFingerprint } from '@/features/card-effect/effectForm'

/** 기본 예상 12개월. 화면의 `SIM_MONTHS` 와 같이 9월부터다. */
const MONTHS = [
  '2026-09',
  '2026-10',
  '2026-11',
  '2026-12',
  '2027-01',
  '2027-02',
  '2027-03',
  '2027-04',
  '2027-05',
  '2027-06',
  '2027-07',
  '2027-08',
]

const OCT = 1
const JAN = 4

/** 시작 월 집합과 회차 길이에서 **실제로 돈이 나가는 달**을 편다. 계약 값이 아니라 파생값이다. */
const coveredMonths = (startIndexes: readonly number[], duration: number): string[] =>
  [
    ...new Set(
      startIndexes.flatMap((start) =>
        Array.from({ length: duration }, (_, i) => start + i).filter((m) => m < MONTH_SLOTS),
      ),
    ),
  ]
    .sort((a, b) => a - b)
    .map((i) => MONTHS[i]!)

const directCard = {
  confirmed: { effectType: 'RECURRING_EXPENSE', direction: 'INCREASE' } as const,
  manWon: 50,
  recurrence: 'MONTHLY',
}

describe('인수 ③ 10월·1월 시작 · 회차 2개월', () => {
  const schedule = { starts: [OCT, JAN], len: 2 }

  it('계약에는 시작 월 두 개와 회차 길이 2가 실린다 — 네 회차가 아니다', () => {
    const request = impactRequest({
      card: 'card:supply',
      ripple: null,
      runs: [[OCT, OCT + 1]],
      schedule,
      basisMonths: MONTHS,
      ...directCard,
    })

    expect(request.months).toEqual(['2026-10', '2027-01'])
    expect(request.runDurationMonths).toBe(2)
    expect(request.scheduleMode).toBe('USER_SELECTED')
    expect(request.scheduleState).toBe('READY')
  })

  it('반복비가 실제로 반영되는 달은 10·11·1·2월뿐이다 — 12월이 끼지 않는다', () => {
    const starts = executionStartIndexes(schedule, [[OCT, OCT + 1]])!
    const covered = coveredMonths(starts, 2)

    expect(covered).toEqual(['2026-10', '2026-11', '2027-01', '2027-02'])
    // 사용자가 고르지 않은 중간 월이 생기지 않는다 (QA-004 완료 기준).
    expect(covered).not.toContain('2026-12')
    expect(covered).not.toContain('2026-09')
  })

  it('직접 효과의 durationMonths 가 회차 길이를 진다 — 실행 월 개수와 섞이지 않는다', () => {
    const request = impactRequest({
      card: 'card:supply',
      ripple: null,
      runs: [[OCT, OCT + 1]],
      schedule,
      basisMonths: MONTHS,
      ...directCard,
    })

    expect(request.effects).toHaveLength(1)
    expect(request.effects[0]!.durationMonths).toBe(2)
    // 실행 월이 둘이라고 기간이 2가 된 것이 아니다 — 회차가 하나여도 길이는 2다.
    const single = impactRequest({
      card: 'card:supply',
      ripple: null,
      runs: [[OCT, OCT + 1]],
      schedule: { starts: [OCT], len: 2 },
      basisMonths: MONTHS,
      ...directCard,
    })
    expect(single.months).toEqual(['2026-10'])
    expect(single.effects[0]!.durationMonths).toBe(2)
  })

  it('회차가 겹치면 요청 월을 만들지 않는다 — 조용히 합치지 않는다', () => {
    // 10월 시작 2개월 회차 다음에 11월 시작을 더하면 11월이 두 번이다.
    const overlapping = impactRequest({
      card: 'card:supply',
      ripple: null,
      runs: [[OCT, OCT + 1]],
      schedule: { starts: [OCT, OCT + 1], len: 2 },
      basisMonths: MONTHS,
      ...directCard,
    })

    expect(overlapping.scheduleState).toBe('OVERLAPPING_RUNS')
    expect(overlapping.months).toEqual([])
  })
})

/**
 * 나비효과 기간은 **기준 실행 월부터의 상대 월**로 계약에 실린다
 * (`card-effect.md` §효과 필드 — `periodAnchor=FIRST_EXECUTION`, `startOffsetMonths`).
 *
 * 화면은 절대 월(`from`/`to`)로 고르고 `rippleFormInput` 이 `anchorMonth` 를 빼서 옮긴다.
 */
describe('인수 ③ FIRST_EXECUTION 1개월 뒤 · 3개월 나비효과', () => {
  /** 10월 시작 카드에 11월~1월(절대 index 2~4) 지출 나비효과를 확정한 상태. */
  const rippleAt = (anchorMonth: number, from: number, to: number): RippleCardInput => ({
    on: true,
    anchorMonth,
    up: { has: false, pct: null, from: null, to: null, confirmed: false },
    down: {
      has: true,
      pct: 10,
      from,
      to,
      confirmed: true,
      confirmedAt: rippleFingerprint(10, from, to),
    },
  } as unknown as RippleCardInput)

  const butterflyOf = (card: RippleCardInput) =>
    impactEffects('card:supply', card, null).find((e) => e.effectRole === 'BUTTERFLY')

  it('11~1월 한 번은 offset 1 · 기간 3으로 나간다', () => {
    const effect = butterflyOf(rippleAt(OCT, OCT + 1, OCT + 3))

    expect(effect).toBeTruthy()
    expect(effect!.startOffsetMonths).toBe(1)
    expect(effect!.durationMonths).toBe(3)
    // 회차마다 반복하는 값이 아니다 — 카드의 가장 이른 시작 월부터 한 번이다.
    expect(effect!.recurrence).toBe('NONE')
    expect(effect!.effectType).toBe('EXPENSE_RATE_CHANGE')
    expect(effect!.rateBasis).toBe('BASELINE_OPERATING_EXPENSE')
  })

  it('적용 달은 11·12·1월이다 — 10월과 2월에는 걸리지 않는다', () => {
    const effect = butterflyOf(rippleAt(OCT, OCT + 1, OCT + 3))!
    const applied = Array.from(
      { length: effect.durationMonths! },
      (_, i) => MONTHS[OCT + effect.startOffsetMonths! + i]!,
    )

    expect(applied).toEqual(['2026-11', '2026-12', '2027-01'])
  })

  /**
   * 카드를 통째로 한 달 뒤로 옮기면 실행 월도 나비효과도 한 달씩 움직여야 한다.
   *
   * <p>여기서 **화면이 나비효과 구간을 함께 옮겨 준 경우**를 검증한다. 화면이 절대 월을
   * 그대로 두면 `anchorMonth` 만 움직여 offset 이 1에서 0으로 줄어드는데, 그 경우는
   * 아래 `통째 이동` 회귀 테스트가 따로 본다.
   */
  it('실행 월은 회차 전체가 함께 움직이고 간격이 보존된다', () => {
    const moved = executionStartIndexes({ starts: [OCT, JAN], len: 2 }, [[OCT + 1, OCT + 2]])

    expect(moved).toEqual([OCT + 1, JAN + 1])
    expect(
      executionSchedule({ startIndexes: moved, runDurationMonths: 2, basisMonths: MONTHS })
        .executionMonths,
    ).toEqual(['2026-11', '2027-02'])
  })

  it('나비효과 구간이 카드와 함께 움직이면 offset·기간이 그대로다', () => {
    const before = butterflyOf(rippleAt(OCT, OCT + 1, OCT + 3))!
    // 카드가 11월 시작으로 옮겨가고 구간도 12~2월로 함께 움직인 경우.
    const after = butterflyOf(rippleAt(OCT + 1, OCT + 2, OCT + 4))!

    expect(after.startOffsetMonths).toBe(before.startOffsetMonths)
    expect(after.durationMonths).toBe(before.durationMonths)
    expect(after.startOffsetMonths).toBe(1)
  })

  /**
   * **회귀 감시** — 화면이 절대 구간을 고정해 둔 채 카드만 옮기면 계약의 상대 월이 달라진다.
   *
   * 이 테스트는 "그때 offset 이 0 이 된다" 는 **현재 동작을 고정**한다. 인수 기준이 요구하는
   * "함께 이동" 은 화면이 구간을 같이 옮겨 줄 때만 성립하므로, 이 값이 바뀌면 화면 쪽 계약
   * 조립이 달라진 것이다 — 검증 문서 §미해결에 함께 적는다.
   */
  it('구간을 고정한 채 카드만 옮기면 offset 이 줄어든다 — 현재 동작을 고정한다', () => {
    const pinned = butterflyOf(rippleAt(OCT + 1, OCT + 1, OCT + 3))!

    expect(pinned.startOffsetMonths).toBe(0)
    expect(pinned.durationMonths).toBe(3)
  })

  /**
   * 확정 지문(`confirmedAt`)은 **확정 시점에 해결된 구간**을 담는다. 그래서 배치 이동이
   * 구간을 바꾸면 확정이 저절로 풀리고 효과가 나가지 않는다 (`simulation.tsx` `editRip`).
   *
   * <p>구간을 고정(`from`/`to`)해 두면 카드를 옮겨도 구간이 그대로라 **지문이 계속 맞는다** —
   * 확정이 풀리지 않은 채 `anchorMonth` 만 움직여 상대 월이 조용히 바뀐다.
   * 두 갈래를 함께 고정해 둔다 (검증 문서 QA004-B).
   */
  it('구간이 배치를 따라 움직이면 확정이 풀린다 — 옛 확정을 새 구간에 쓰지 않는다', () => {
    const mark = rippleFingerprint(10, OCT + 1, OCT + 3)

    // 배치가 움직여 구간이 12~2월로 다시 해결됐다.
    expect(isRippleConfirmed(mark, 10, OCT + 2, OCT + 4)).toBe(false)
    // 같은 구간이면 확정이 유지된다.
    expect(isRippleConfirmed(mark, 10, OCT + 1, OCT + 3)).toBe(true)
  })

  it('구간을 고정해 두면 카드를 옮겨도 확정이 유지된다 — 그래서 offset 만 바뀐다 (QA004-B)', () => {
    const mark = rippleFingerprint(10, OCT + 1, OCT + 3)

    // 카드는 한 달 뒤로 갔지만 고정한 구간은 그대로다 — 지문이 여전히 맞는다.
    expect(isRippleConfirmed(mark, 10, OCT + 1, OCT + 3)).toBe(true)
    // 그 상태에서 계약에 실리는 상대 월은 1 이 아니라 0 이다.
    expect(butterflyOf(rippleAt(OCT + 1, OCT + 1, OCT + 3))!.startOffsetMonths).toBe(0)
  })

  it('확정 지문이 구간과 어긋나면 효과를 싣지 않는다 — 옛 확정을 새 구간에 재사용하지 않는다', () => {
    const stale = {
      on: true,
      anchorMonth: OCT,
      up: { has: false, pct: null, from: null, to: null, confirmed: false },
      down: {
        has: true,
        pct: 10,
        from: OCT + 1,
        to: OCT + 3,
        // 다른 구간에서 찍은 지문이다.
        confirmed: false,
        confirmedAt: rippleFingerprint(10, OCT, OCT + 2),
      },
    } as unknown as RippleCardInput

    expect(butterflyOf(stale)).toBeUndefined()
  })
})
