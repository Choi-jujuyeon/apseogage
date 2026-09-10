/**
 * 카드 초안 — presetId · 정수 원 · 결제 조건 기준의 상태와, 화면이 아직 쓰는 이름·만원
 * 형태(`picked`/`amounts`/`plans`/`autos`)와의 양방향 어댑터.
 *
 * `SimPick`·`SimWhen` 은 카드를 **이름 문자열**로, 금액을 **부호 있는 만원**으로 다룬다.
 * FE-012 Spec §2026-09-10 설계 개정 ② 는 `cards` 를 옆에 두고 기존 필드를 어댑터로 파생시켜
 * 화면별로 옮기기로 했다. 여기 함수는 순수하며 계산이 아니라 표기·식별자 변환이다.
 */
import {
  CARD_CATEGORIES,
  CARD_PRESETS,
  LUMP_SUM,
  allowsInstallment,
  isCashOutflow,
  type CardCategoryCode,
  type CardPreset,
  type EffectType,
  type PaymentTerms,
} from '@/entities/scenario-card'
import { WON_PER_MAN } from '@/shared/lib/money'

/** 사용자 정의 카드의 LLM 분류 상태 (CARD-10 `classification` 제안). */
export type ClassificationState = 'IDLE' | 'CLASSIFYING' | 'SUGGESTED' | 'UNAVAILABLE' | 'STALE'

export type CardSource =
  | { kind: 'PRESET'; presetId: string }
  | {
      kind: 'CUSTOM'
      title: string
      category: CardCategoryCode | null
      classification: ClassificationState
    }

/** SimWhen 의 회차 — 시작 월 인덱스 여러 개와 길이. 반복 카드만 쓴다. */
export interface CardSchedule {
  starts: number[]
  len: number
}

export interface CardDraft {
  /** 초안 안의 식별자. 같은 프리셋을 여러 장 넣을 수 있게 presetId 와 분리한다. */
  cardId: string
  source: CardSource
  /** 분기 축 — 프리셋 값 또는 CARD-10 제안을 사용자가 확정한 값. */
  effectType: EffectType
  /** 정수 원 절댓값. `null` 은 미입력이며 `0` 이 아니다. 일수(DAY) 카드는 여기 담지 않는다. */
  amountWon: number | null
  /** 일회 금액 유출만. 그 밖에는 `null` (card-effect.md). */
  paymentTerms: PaymentTerms | null
  /** 반복 카드의 회차. 일회성 카드의 실행 월은 SimPlace 배치가 정한다. */
  schedule: CardSchedule | null
  autoPlaced: boolean
}

/** 화면이 아직 쓰는 이름 키 형태. ⑤ 에서 화면이 `cards` 로 옮기면 사라진다. */
export interface LegacyCardFields {
  picked: string[] | null
  /** 이름 → 부호 있는 만원. 유출이 음수다 (`SIM_MONEY` 관례). */
  amounts: Record<string, number>
  pickState: { mine: unknown[][]; chainEdit: Record<string, unknown> }
  plans: Record<string, CardSchedule> | null
  autos: Record<string, boolean> | null
}

const presetByTitle = new Map<string, CardPreset>(CARD_PRESETS.map((p) => [p.title, p]))
const categoryByLabel = new Map<string, CardCategoryCode>(
  CARD_CATEGORIES.map((c) => [c.label, c.code]),
)

/** 부호 있는 만원 → 정수 원 절댓값. 소수 만원은 반올림으로 원 정수를 만든다 (1.5 → 15000). */
const manWonToWon = (manWon: unknown): number | null =>
  typeof manWon === 'number' && Number.isFinite(manWon)
    ? Math.round(Math.abs(manWon) * WON_PER_MAN)
    : null

const customCategory = (mine: unknown[][], title: string): CardCategoryCode | null => {
  const row = mine.find((r) => r[0] === title)
  const label = row?.[4]
  return typeof label === 'string' ? (categoryByLabel.get(label) ?? null) : null
}

export const customCardId = (title: string): string => `custom:${title}`

/** 이름·만원 형태에서 카드 초안을 파생한다. `picked` 순서를 유지한다. */
export function cardsFromLegacy(legacy: LegacyCardFields): Record<string, CardDraft> {
  const cards: Record<string, CardDraft> = {}
  for (const name of legacy.picked ?? []) {
    const preset = presetByTitle.get(name)
    const schedule = legacy.plans?.[name]
    const base = {
      amountWon: manWonToWon(legacy.amounts[name]),
      schedule: schedule ? { starts: [...schedule.starts], len: schedule.len } : null,
      autoPlaced: legacy.autos?.[name] ?? false,
    }
    if (preset) {
      const { effectType, valueUnit } = preset.directInputSchema
      cards[preset.presetId] = {
        cardId: preset.presetId,
        source: { kind: 'PRESET', presetId: preset.presetId },
        effectType,
        ...base,
        amountWon: valueUnit === 'KRW' ? base.amountWon : null,
        paymentTerms: allowsInstallment(preset) ? LUMP_SUM : null,
      }
    } else {
      const cardId = customCardId(name)
      cards[cardId] = {
        cardId,
        source: {
          kind: 'CUSTOM',
          title: name,
          category: customCategory(legacy.pickState.mine, name),
          classification: 'IDLE',
        },
        effectType: 'RECURRING_EXPENSE',
        ...base,
        paymentTerms: null,
      }
    }
  }
  return cards
}

const presetOf = (card: CardDraft): CardPreset | undefined => {
  const { source } = card
  if (source.kind !== 'PRESET') return undefined
  return CARD_PRESETS.find((p) => p.presetId === source.presetId)
}

const titleOf = (card: CardDraft): string =>
  card.source.kind === 'CUSTOM' ? card.source.title : (presetOf(card)?.title ?? card.cardId)

/** 표시 부호. 유출은 음수, 유입·비용 절감은 양수 — 카드의 나비효과 설명과 같은 방향이다. 사용자 정의 카드는 유출로 본다. */
const signOf = (card: CardDraft): -1 | 1 => {
  const preset = presetOf(card)
  return preset && !isCashOutflow(preset.directInputSchema) ? 1 : -1
}

/**
 * 카드 초안에서 이름·만원 형태를 파생한다. `pickState` 는 화면 표시 전용이라 만들지 않는다.
 * 금액이 없는 카드(일수 카드·미입력)는 `previousAmounts` 의 값을 유지한다.
 */
export function legacyFromCards(
  cards: Record<string, CardDraft>,
  previousAmounts: Record<string, number> = {},
): Pick<LegacyCardFields, 'picked' | 'amounts' | 'plans' | 'autos'> {
  const list = Object.values(cards)
  const amounts: Record<string, number> = { ...previousAmounts }
  const plans: Record<string, CardSchedule> = {}
  const autos: Record<string, boolean> = {}
  for (const card of list) {
    const name = titleOf(card)
    if (card.amountWon !== null) amounts[name] = (signOf(card) * card.amountWon) / WON_PER_MAN
    if (card.schedule) plans[name] = { starts: [...card.schedule.starts], len: card.schedule.len }
    autos[name] = card.autoPlaced
  }
  return { picked: list.map(titleOf), amounts, plans, autos }
}

const LEGACY_KEYS: readonly (keyof LegacyCardFields)[] = [
  'picked',
  'amounts',
  'pickState',
  'plans',
  'autos',
]

/**
 * 초안 패치를 적용하면서 `cards` 와 이름·만원 필드를 서로 맞춘다.
 * 레거시 필드 패치는 레거시 값을 그대로 두고 `cards` 만 다시 파생한다 — 화면이 보는 값은 바뀌지 않는다.
 * `cards` 패치는 레거시 필드를 파생한다 — `cards` 로 옮긴 화면이 아직 옛 화면과 같은 초안을 공유한다.
 */
export function reconcileCards<T extends LegacyCardFields & { cards: Record<string, CardDraft> }>(
  previous: T,
  patch: Partial<T>,
): T {
  const next = { ...previous, ...patch }
  if (patch.cards) return { ...next, ...legacyFromCards(patch.cards, next.amounts) }
  if (LEGACY_KEYS.some((key) => key in patch)) return { ...next, cards: cardsFromLegacy(next) }
  return next
}
