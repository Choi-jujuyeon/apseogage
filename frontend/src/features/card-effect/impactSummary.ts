import { RIPPLE_SIDES, confirmRippleSide, type RippleCardInput } from './effectForm'
import type { CardImpactEffect, CardImpactResult } from './impactApi'

/**
 * CARD-09 요약의 **입력 조립**과 **상태 전이**.
 *
 * <h2>확정 입력만 싣는다</h2>
 * `BR-035` 가 "AI 종합 영향 요약은 확정 입력을 설명한다" 고 정했고 `FR-AI-004` 가 요약에
 * 새 효과를 섞지 말라고 한다. 그래서 payload 는 MR 3 의 검증기(`confirmRippleSide`)를
 * 통과한 효과만 담는다 — 미입력·꺼짐·기간 누락은 애초에 실리지 않는다.
 *
 * <p>확정 효과가 하나도 없으면 **호출하지 않는다.** 설명할 입력이 없는데 부르면 모델이
 * 없는 내용을 지어낼 자리를 준다.
 *
 * <h2>비율은 분수로 보낸다</h2>
 * `confirmRippleSide` 가 `10%` 를 `0.1` 로 바꾼다. 화면 표기(%)를 그대로 보내면 서버가
 * 열 배로 읽는다. 단위 환산은 검증기 한 곳에서만 한다.
 */

export type ImpactStatus = 'IDLE' | 'REQUESTING' | 'AVAILABLE' | 'UNAVAILABLE' | 'STALE'

/**
 * 요청 컨텍스트. 카드·확정 효과·실행 월 셋이다.
 *
 * 셋 중 하나라도 바뀌면 앞서 받은 문장은 다른 입력을 설명하는 것이 된다 (FR-SCN-016).
 */
export interface ImpactKey {
  card: string
  effects: readonly string[]
  months: readonly string[]
}

export interface ImpactState {
  status: ImpactStatus
  key: ImpactKey | null
  /** 진행 중이거나 마지막으로 끝난 요청. `0` 은 요청한 적 없음. */
  requestId: number
  /** 확정 입력을 설명한 문장. 장애·불일치면 `null` 이다. */
  summary: string | null
  limitations: readonly string[]
}

export const IDLE_IMPACT: ImpactState = {
  status: 'IDLE',
  key: null,
  requestId: 0,
  summary: null,
  limitations: [],
}

/** 카드의 직접 효과. **사장님이 입력한 금액이 있을 때만** 넘긴다 — 데모 상수를 싣지 않는다. */
export interface DirectImpactInput {
  effectType: string
  direction: string
  valueUnit: string
  /** 원 단위 정수. `null` 이면 직접 효과를 싣지 않는다. */
  value: number | null
  recurrence: string
  startOffsetMonths: number
  durationMonths: number
}

/**
 * CARD-09 에 보낼 효과 목록을 만든다.
 *
 * @returns 확정된 것만. 하나도 없으면 빈 배열이고, 호출자는 그때 요청하지 않는다
 */
export function impactEffects(
  card: string,
  cfg: RippleCardInput | null | undefined,
  direct?: DirectImpactInput | null,
): CardImpactEffect[] {
  const out: CardImpactEffect[] = []

  if (direct && typeof direct.value === 'number' && Number.isFinite(direct.value)) {
    out.push({
      effectRole: 'DIRECT',
      effectType: direct.effectType,
      enabled: true,
      inputMode: 'DIRECT',
      value: direct.value,
      valueUnit: direct.valueUnit,
      direction: direct.direction,
      valueOperation: 'DELTA',
      recurrence: direct.recurrence,
      startOffsetMonths: direct.startOffsetMonths,
      durationMonths: direct.durationMonths,
    })
  }

  // 꺼진 카드의 나비효과는 계산에서 빠지므로 요약에도 넣지 않는다 (FR-SCN-020).
  if (cfg?.on) {
    for (const side of RIPPLE_SIDES) {
      // 0 으로 확정한 효과는 적용할 것이 없어 설명할 입력이 아니다.
      if (!cfg[side]?.has || cfg[side].pct === 0) continue
      const { draft } = confirmRippleSide(card, cfg, side)
      if (!draft) continue
      out.push({
        effectRole: 'BUTTERFLY',
        effectType: side === 'up' ? 'REVENUE_RATE_CHANGE' : 'EXPENSE_RATE_CHANGE',
        enabled: true,
        inputMode: 'DIRECT',
        value: draft.value,
        valueUnit: draft.valueUnit,
        direction: draft.direction,
        valueOperation: 'DELTA',
        rateBasis: draft.rateBasis ?? undefined,
        recurrence: 'NONE',
        startOffsetMonths: draft.startOffsetMonths,
        durationMonths: draft.durationMonths,
      })
    }
  }

  return out
}

/** 효과 목록을 키로 압축한다. 값·기간·기준이 바뀌면 다른 키다. */
export const impactKey = (
  card: string,
  effects: readonly CardImpactEffect[],
  months: readonly string[],
): ImpactKey => ({
  card,
  effects: effects.map((e) => JSON.stringify(e)),
  months: [...months],
})

export const sameImpactKey = (a: ImpactKey | null, b: ImpactKey | null): boolean => {
  if (a === null || b === null) return a === b
  return (
    a.card === b.card &&
    a.effects.length === b.effects.length &&
    a.effects.every((e, i) => e === b.effects[i]) &&
    a.months.length === b.months.length &&
    a.months.every((m, i) => m === b.months[i])
  )
}

export const beginImpact = (state: ImpactState, key: ImpactKey, requestId: number): ImpactState => ({
  ...state,
  status: 'REQUESTING',
  key,
  requestId,
})

/**
 * 응답을 반영한다. 다른 `requestId` 의 응답은 버린다 — 입력을 고치고 다시 누르면
 * 먼저 보낸 요청이 나중에 도착할 수 있다.
 *
 * <p>호출 실패(`null`)와 서버의 `UNAVAILABLE` 을 같게 다룬다. 계약에 갈래가 하나뿐이라
 * 없는 구분을 만들지 않는다. 어느 쪽이든 입력·저장 경로는 살아 있다 (FR-AI-013).
 */
export function resolveImpact(
  state: ImpactState,
  requestId: number,
  result: CardImpactResult | null,
): ImpactState {
  if (state.status !== 'REQUESTING' || state.requestId !== requestId) return state

  if (!result || !result.available || !result.summary) {
    return {
      ...state,
      status: 'UNAVAILABLE',
      summary: null,
      limitations: result?.limitations ?? [],
    }
  }

  return {
    ...state,
    status: 'AVAILABLE',
    summary: result.summary,
    limitations: result.limitations,
  }
}

/**
 * 입력이 바뀌면 앞선 요약은 `STALE` 이다 (FR-SCN-016).
 *
 * <p>문장을 지우지 않고 남긴다 — 비율을 한 칸 고친 순간 화면이 비면 무엇을 읽고 있었는지
 * 잃는다. 대신 이전 입력의 설명이라는 것을 화면이 표시한다.
 */
export function invalidateImpact(state: ImpactState, key: ImpactKey): ImpactState {
  if (state.status === 'IDLE' || sameImpactKey(state.key, key)) return state
  return { ...state, status: 'STALE', key }
}
