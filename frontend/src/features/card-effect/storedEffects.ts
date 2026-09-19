import type { EditorCard, EditorEffect } from '@/features/scenario-draft/scenarioEditorApi'
import {
  confirmRecommendationDraft,
  type RecommendationFormInput,
} from '@/features/card-library/recommendationDraft'
import type { EffectSuggestion } from '@/features/card-library/recommendation'

export type StoredEffectInput = RecommendationFormInput & { enabled: boolean }
export function storedEffectBands(card: EditorCard, months: string[]) {
  const first = Math.min(...card.executionMonths.map(month => months.indexOf(month)))
  if (!Number.isFinite(first) || first < 0) return []
  return card.effects.flatMap((effect, index) => {
    if (effect.effectRole !== 'BUTTERFLY' || !effect.enabled || !effect.confirmedByUser ||
      effect.periodAnchor !== 'FIRST_EXECUTION' || effect.value == null ||
      typeof effect.startOffsetMonths !== 'number' || typeof effect.durationMonths !== 'number') return []
    const from = first + effect.startOffsetMonths, to = from + effect.durationMonths - 1
    if (from < 0 || to < from || to >= months.length) return []
    const value = effect.valueUnit === 'RATE' ? Number((effect.value * 100).toFixed(4)) + '%' : effect.value.toLocaleString('ko-KR') + (effect.valueUnit === 'KRW' ? '원' : '일')
    const type = effect.effectType.includes('EXPENSE') ? '지출' : effect.effectType === 'SETTLEMENT_DELAY' ? '입금 지연' : '매출'
    const label = type + ' ' + value + (effect.direction === 'DECREASE' ? ' 감소' : ' 증가')
    return [{id: effect.effectId ?? String(index), from, to, label}]
  })
}
const types = [
  'ONE_TIME_EXPENSE',
  'RECURRING_EXPENSE',
  'ONE_TIME_INCOME',
  'RECURRING_INCOME',
  'REVENUE_RATE_CHANGE',
  'EXPENSE_RATE_CHANGE',
  'SETTLEMENT_DELAY',
]
export function editableEffect(effect: EditorEffect) {
  return (
    effect.effectRole === 'BUTTERFLY' &&
    effect.inputMode === 'DIRECT' &&
    effect.periodAnchor === 'FIRST_EXECUTION' &&
    types.includes(effect.effectType) &&
    ['KRW', 'RATE'].includes(effect.valueUnit) &&
    effect.rateBasis !== 'BASELINE_COST_ITEM'
  )
}
export function effectInputs(effects: EditorEffect[]): StoredEffectInput[] {
  return effects.map((effect) => ({
    enabled: effect.enabled,
    value:
      effect.value == null
        ? ''
        : String(
            effect.valueUnit === 'RATE' ? Number((effect.value * 100).toFixed(8)) : effect.value,
          ),
    direction: effect.direction as StoredEffectInput['direction'],
    rateBasis: typeof effect.rateBasis === 'string' ? effect.rateBasis : '',
    startOffsetMonths: effect.startOffsetMonths == null ? '' : String(effect.startOffsetMonths),
    durationMonths: effect.durationMonths == null ? '' : String(effect.durationMonths),
    confirmed: effect.confirmedByUser,
  }))
}
/** CARD-03 replaces the array: retain IDs, direct effects and unsupported advanced settings. */
export function storedEffects(
  card: EditorCard,
  inputs: StoredEffectInput[],
  months: string[],
): EditorEffect[] {
  if (inputs.length !== card.effects.length) throw Error('효과 목록을 다시 확인해 주세요.')
  return card.effects.map((effect, index) => {
    // Resolved fields belong to responses, not user input.
    const { resolvedBasis: _basis, resolvedPeriod: _period, ...original } = effect
    if (!editableEffect(effect)) return original
    const input = inputs[index]!
    if (!input.enabled) return { ...original, enabled: false }
    const result = confirmRecommendationDraft(
      {
        suggestionId: String(index),
        title: '',
        reason: '',
        effectType: effect.effectType as EffectSuggestion['effectType'],
        direction: input.direction,
        rateBasis: input.rateBasis,
        sourceRefs: [],
        limitations: [],
      },
      input,
    )
    if (result.error) throw Error(result.error)
    const value = result.draft!
    if (effect.effectType === 'REVENUE_RATE_CHANGE' && input.rateBasis !== 'BASELINE_REVENUE')
      throw Error('매출 변화는 기본 예상 매출을 기준으로 입력해 주세요.')
    if (value.valueUnit === 'RATE' && !/^\d+(?:\.\d{1,4})?$/.test(input.value.trim()))
      throw Error('비율은 소수점 네 자리까지 입력해 주세요.')
    const starts = card.executionMonths.map((month) => months.indexOf(month))
    const first = Math.min(...starts)
    if (
      !starts.length ||
      starts.some((start) => start < 0) ||
      first + value.startOffsetMonths + value.durationMonths > months.length
    )
      throw Error('효과 기간은 첫 실행 월부터 예상 기간 안에 있어야 해요.')
    if (value.valueUnit === 'RATE' && value.value > 0.6)
      throw Error('비율은 0~60%로 입력해 주세요.')
    const { suggestionId: _id, ...fields } = value
    return { ...original, ...fields, enabled: true }
  })
}
