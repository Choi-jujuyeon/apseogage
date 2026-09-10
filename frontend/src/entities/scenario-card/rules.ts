/**
 * 카드 프리셋에서 파생되는 규칙. 순수 함수이며 계산이 아니라 계약 해석이다.
 * 근거: docs/api-spec/card-effect.md §계산·기간 규칙, 2026-09-10 설계 결정.
 */
import type { CardPreset, EffectType, PaymentTerms, Recurrence } from './model'

/** 한 번 발생하는 효과. 기간 단계에서 월 레일 대신 결제 조건을 고른다. */
export const isOneTime = (effectType: EffectType): boolean => effectType.startsWith('ONE_TIME')

/** 매월 반복하는 효과. 기간 단계에서 시작 월·길이를 고른다. */
export const recurrenceOf = (effectType: EffectType): Recurrence =>
  effectType.startsWith('RECURRING') ? 'MONTHLY' : 'NONE'

/** 현금이 나가는 효과인지. 표시 색·부호에만 쓴다. */
export const isCashOutflow = (effectType: EffectType): boolean =>
  effectType === 'ONE_TIME_EXPENSE' || effectType === 'RECURRING_EXPENSE'

/** 분할은 일회 금액 유출만 허용한다 (card-effect.md). 유입·반복·비율은 일시불 고정이다. */
export const allowsInstallment = (preset: CardPreset): boolean =>
  preset.directInputSchema.effectType === 'ONE_TIME_EXPENSE' &&
  preset.directInputSchema.valueUnit === 'KRW'

export const LUMP_SUM: PaymentTerms = { mode: 'LUMP_SUM', installmentMonths: 1, upfrontRate: 0 }

/** 분할 개월 수. 2 이상 정수만 유효하다. 아니면 `null` 을 돌려주고 값을 바꾸지 않는다. */
export const installmentTerms = (months: number): PaymentTerms | null =>
  Number.isInteger(months) && months >= 2
    ? { mode: 'INSTALLMENT', installmentMonths: months, upfrontRate: 0 }
    : null

/** 금액 옆에 붙는 단위 표기. 프로토타입이 전부 `월` 이던 것을 실제 주기로 나눈다. */
export const unitLabelOf = (preset: CardPreset): string => {
  const { effectType, valueUnit } = preset.directInputSchema
  if (valueUnit === 'DAY') return '일'
  if (valueUnit === 'RATE') return '%'
  return isOneTime(effectType) ? '한 번' : '매월'
}
