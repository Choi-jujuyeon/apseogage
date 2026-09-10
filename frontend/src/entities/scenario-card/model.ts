/**
 * 시나리오 카드 프리셋의 FE 내부 표시 모델.
 *
 * HTTP DTO 가 아니다 — `CARD-01~03` 은 REVIEW 상태이고, 실제 연동 시 승인된 계약과
 * 어댑터에서 대응한다 (docs/specs/2026-09-08-card-library-fe012.md §핵심 설계 3).
 * 카드는 이름이 아니라 `presetId` 로 구분한다. 동일 이름 카드가 여럿일 수 있다.
 */

export type CardCategoryCode = 'PEOPLE' | 'STORE' | 'MARKETING' | 'FINANCE' | 'SUPPLY' | 'EXTERNAL'

export interface CardCategory {
  code: CardCategoryCode
  /** 화면 표시 이름. `CARD-01` 의 category Enum 과의 대응은 아직 확정되지 않았다. */
  label: string
  icon: string
}

/** 금액이 발생하는 주기. 프로토타입이 26장을 전부 `월` 로 표시하던 것을 실제 주기로 나눈다. */
export type ScheduleKind = 'MONTHLY' | 'ONE_TIME' | 'TIMES_PER_YEAR' | 'AS_NEEDED'

export interface ScheduleSchema {
  kind: ScheduleKind
  /** `TIMES_PER_YEAR` 일 때 연간 평균 횟수. 그 밖에는 null 이다. */
  timesPerYear: number | null
  /** 금액 옆에 붙는 단위 표기 — `매월` · `한 번` · `1년에 평균 2회` 등. */
  unitLabel: string
}

export type EffectDirection = 'INFLOW' | 'OUTFLOW'
export type EffectKind = 'DIRECT' | 'RATE' | 'QUALITATIVE'

export interface EffectSchema {
  kind: EffectKind
  /** 화면에 그대로 보이는 문구. */
  label: string
  direction: EffectDirection | null
  /** `RATE` 의 퍼센트. 부호 없이 크기만 담고 방향은 `direction` 이 정한다. */
  ratePercent: number | null
  /** `DIRECT` 의 정수 원. 0 이상 절댓값이다. */
  valueWon: number | null
}

export interface DirectInputSchema {
  /** 사용자가 넣기 전에는 값이 없다. `null` 이며 `0` 이 아니다 (`CARD-01` 구현 메모). */
  defaultValue: null
  /** 금액을 요구하지 않는 프리셋은 false 다. */
  required: boolean
  /** `0` 을 유효한 값으로 받는지. */
  allowZero: boolean
  /** 금액의 방향. 입력값은 절댓값이고 부호를 쓰지 않는다 (v6 §7). */
  direction: EffectDirection | null
  /** 표시용 예시 금액(정수 원, 절댓값). **확인 없이 확정값으로 쓰지 않는다.** */
  exampleValueWon: number | null
}

export interface CardPreset {
  presetId: string
  title: string
  icon: string
  category: CardCategoryCode
  directInputSchema: DirectInputSchema
  effectSchemas: EffectSchema[]
  scheduleSchema: ScheduleSchema
  relatedPresetIds: string[]
  conflictPresetIds: string[]
  /** 프로토타입 표기와 카드 자체의 나비효과가 어긋나 `CARD-01` 승인 때 확인할 항목. */
  contractNote: string | null
}
