import type { PublicCardPreset } from '@/features/card-library/publicCatalog'
import type { EditorScenario } from './scenarioEditorApi'
export function cardCreateInput(preset: PublicCardPreset, amountMan: number | undefined) {
  const schema = preset.directInputSchema
  const value = amountMan == null ? NaN : Math.abs(amountMan) * 10000
  if (
    !preset.actionType ||
    !Number.isSafeInteger(value) ||
    schema.valueUnit !== 'KRW' ||
    schema.amountBasis === 'UNRESOLVED' ||
    schema.direction === 'NONE' ||
    schema.min == null ||
    schema.max == null ||
    value < schema.min ||
    value > schema.max
  )
    throw new Error('카드의 입력 기준과 직접 입력한 금액을 확인해 주세요.')
  const recurring = schema.effectType.startsWith('RECURRING_')
  return {
    kind: preset.kind,
    actionType: preset.actionType,
    presetId: preset.presetId,
    title: preset.title,
    effects: [
      {
        effectRole: 'DIRECT',
        effectType: schema.effectType,
        enabled: true,
        inputMode: 'DIRECT',
        value,
        valueUnit: 'KRW',
        direction: schema.direction,
        valueOperation: 'DELTA',
        rateBasis: null,
        scope: { type: 'STORE', referenceKey: null },
        changeCause: 'USER_ESTIMATE',
        costLink: null,
        periodAnchor: 'EACH_EXECUTION',
        startOffsetMonths: 0,
        durationMonths: null,
        recurrence: recurring ? 'MONTHLY' : 'NONE',
        paymentTerms:
          schema.effectType === 'ONE_TIME_EXPENSE'
            ? { mode: 'LUMP_SUM', installmentMonths: 1, upfrontRate: 0 }
            : null,
        source: 'USER_INPUT',
        confirmedByUser: true,
      },
    ],
    scheduleMode: 'USER_SELECTED',
    executionMonths: [],
    allowedMonths: [],
    runDurationMonths: null,
    locked: false,
  }
}
export type DatedPlans = Record<string, { starts: number[]; len: number }>
export function timelineInput(draft: EditorScenario, months: string[], plans: DatedPlans, autos: Record<string, boolean> = {}, allowed: Record<string, number[]> = {}) {
  if (!months.length || months.some((m) => !/^\d{4}-(0[1-9]|1[0-2])$/.test(m)))
    throw new Error('기준 연월을 확인해 주세요.')
  const moves = Object.entries(plans).map(([cardId, p]) => {
    if (
      !draft.cards.some((c) => c.cardId === cardId) ||
      !p.starts.length ||
      !Number.isInteger(p.len) ||
      p.len < 1 ||
      p.starts.some((i) => !Number.isInteger(i) || i < 0 || i + p.len > months.length)
    )
      throw new Error('카드 시작 연월과 기간을 확인해 주세요.')
    const occupied = new Set<number>()
    for (const start of p.starts)
      for (let i = start; i < start + p.len; i++) {
        // 겹치면 같은 카드가 두 번 실행되며 효과가 중복 계산된다. 규칙은 유지하되,
        // 원하는 것이 "여러 달 중 택1" 이면 맡기기로 가는 길을 함께 알려준다 (FR-SCN-004 —
        // 누락 항목과 **입력 방법**을 안내한다). Spec 2026-09-22-card-input-and-preview §B
        if (occupied.has(i))
          throw new Error(
            '같은 카드의 실행 기간이 겹쳐요. 시작 달을 한 달만 고른 뒤 ‘알아서 정해주세요’를 켜면 여러 달 중에서 골라드려요.',
          )
        occupied.add(i)
      }
    const allowedStarts = allowed[cardId] ?? []
    if (autos[cardId] && (!allowedStarts.length || allowedStarts.some(i=>!Number.isInteger(i)||i<0||i+p.len>months.length) || p.starts.some(i=>!allowedStarts.includes(i))))
      throw Error('허용 월에 현재 회차 시작 달을 포함해 주세요.')
    return {
      cardId,
      scheduleMode: autos[cardId] ? 'AUTO_PLACED' : 'USER_SELECTED',
      executionMonths: p.starts.map((i) => months[i]!),
      allowedMonths: autos[cardId] ? [...new Set(allowedStarts)].sort((a,b)=>a-b).map(i=>months[i]!) : [],
      runDurationMonths: p.len,
    }
  })
  return {
    expectedScenarioVersion: draft.scenarioVersion,
    operatingPolicy: draft.operatingPolicy,
    moves,
  }
}
/**
 * V8_20260924 — 유보 비율은 두 유형 모두 확인받는다 (FR-SCN-027 · BR-046).
 * `current` 는 더 이상 펼치지 않는다 — 예전 V6·V7 초안도 이 화면에서 다시 저장하면
 * 사용자가 비율을 다시 확인한 것이므로 V8 로 올라간다 (Spec 2026-09-25 §핵심 설계 3).
 */
export function operatingPolicyInput(type: string, percent: number) {
  if (type !== 'MAX_REVENUE' && type !== 'KEEP_RESERVE') throw Error('운영 유형을 확인해 주세요.')
  if (!Number.isFinite(percent) || percent < 10 || percent > 70)
    throw Error('남겨둘 비율을 확인해 주세요.')
  return {
    basis: 'BASELINE_NET_CASHFLOW' as const,
    targetMetric: 'MONTH_NET_CASHFLOW' as const,
    policyVersion: 'V8_20260924' as const,
    profileType: type === 'MAX_REVENUE' ? ('MAX_REVENUE' as const) : ('KEEP_RESERVE' as const),
    reserveRatio: percent / 100,
  }
}
