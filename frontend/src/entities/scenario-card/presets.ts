/**
 * 프로토타입 `PICK_CATS` 26장을 계약 있는 데이터로 옮긴 것.
 *
 * 원본: frontend/src/pages/ui/simulation.tsx 의 `PICK_CATS` 와 `RIPPLE`.
 * 제목·아이콘·효과 문구는 원본 그대로다. 금액은 부호를 떼어 정수 원 절댓값으로 두고
 * 방향을 따로 적었다. 주기는 원본이 전부 `월` 이었으나, 같은 카드의 나비효과가
 * "한 번에 나가요"·"원금 회수"·"첫 달만"·"1년에 평균 2회" 라고 말하는 카드는 그
 * 설명을 따랐다 — 어긋난 카드에는 `contractNote` 를 남겼다.
 *
 * 같은 폴더의 v7 호환 목 `prototype-data.ts` 의 `LF_DATA.cardLibrary`(이전 세대 16장)는
 * `월` 접두어가 없는 금액을 일시금으로 쓴다 (`커피머신 구매 -500만원`, `대출 상환 -300만원`).
 * 위 판단은 그 표기 규칙과도 일치한다.
 */
import type {
  CardCategory,
  CardPreset,
  DirectInputSchema,
  EffectDirection,
  EffectSchema,
  ScheduleSchema,
} from './model'

export const CARD_CATEGORIES: readonly CardCategory[] = [
  { code: 'PEOPLE', label: '인력', icon: 'people' },
  { code: 'STORE', label: '매장 · 설비', icon: 'store' },
  { code: 'MARKETING', label: '판매 · 마케팅', icon: 'megaphone' },
  { code: 'FINANCE', label: '자금 · 고정비', icon: 'money' },
  { code: 'SUPPLY', label: '공급 · 운영', icon: 'box' },
  { code: 'EXTERNAL', label: '외부 변화', icon: 'bolt' },
]

const monthly = (): ScheduleSchema => ({ kind: 'MONTHLY', timesPerYear: null, unitLabel: '매월' })
const oneTime = (): ScheduleSchema => ({ kind: 'ONE_TIME', timesPerYear: null, unitLabel: '한 번' })
const timesPerYear = (n: number): ScheduleSchema => ({
  kind: 'TIMES_PER_YEAR',
  timesPerYear: n,
  unitLabel: `1년에 평균 ${n}회`,
})
const asNeeded = (unitLabel: string): ScheduleSchema => ({
  kind: 'AS_NEEDED',
  timesPerYear: null,
  unitLabel,
})

const amount = (direction: EffectDirection, exampleValueWon: number): DirectInputSchema => ({
  defaultValue: null,
  required: true,
  allowZero: false,
  direction,
  exampleValueWon,
})
const noAmount = (): DirectInputSchema => ({
  defaultValue: null,
  required: false,
  allowZero: true,
  direction: null,
  exampleValueWon: null,
})

const rate = (label: string, ratePercent: number, direction: EffectDirection): EffectSchema => ({
  kind: 'RATE',
  label,
  direction,
  ratePercent,
  valueWon: null,
})
const direct = (label: string, valueWon: number, direction: EffectDirection): EffectSchema => ({
  kind: 'DIRECT',
  label,
  direction,
  ratePercent: null,
  valueWon,
})
const qualitative = (label: string): EffectSchema => ({
  kind: 'QUALITATIVE',
  label,
  direction: null,
  ratePercent: null,
  valueWon: null,
})

const ONE_TIME_NOTE =
  '프로토타입 카드는 월 로 표시하지만 같은 카드의 나비효과는 한 번에 나가는 돈으로 설명한다. 주기는 나비효과를 따랐다.'
const REVERSED_NOTE =
  '프로토타입 카드는 나가는 돈으로 표시하지만 같은 카드의 나비효과는 들어오는 돈(절감)으로 설명한다. 방향은 카드 표기를 유지했고 CARD-01 승인 때 확정한다.'

export const CARD_PRESETS: readonly CardPreset[] = [
  /* ── 인력 ─────────────────────────────────────────────── */
  {
    presetId: 'hire-staff',
    title: '직원 채용',
    icon: 'people',
    category: 'PEOPLE',
    directInputSchema: amount('OUTFLOW', 2_800_000),
    effectSchemas: [rate('매출 +8%', 8, 'INFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['run-ads', 'launch-new-menu'],
    conflictPresetIds: [],
    contractNote: '원본 나비효과의 대안 "직원 1명 줄이기" 는 프리셋에 없어 conflict 에서 뺐다.',
  },
  {
    presetId: 'hire-part-timer',
    title: '알바 채용',
    icon: 'people',
    category: 'PEOPLE',
    directInputSchema: amount('OUTFLOW', 1_200_000),
    effectSchemas: [rate('매출 +3%', 3, 'INFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['run-ads'],
    conflictPresetIds: ['hire-staff'],
    contractNote: null,
  },
  {
    presetId: 'raise-pay',
    title: '급여 인상 · 보너스',
    icon: 'people',
    category: 'PEOPLE',
    directInputSchema: amount('OUTFLOW', 600_000),
    effectSchemas: [qualitative('이직 위험 감소')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['hire-staff'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'change-work-hours',
    title: '근무시간 변경',
    icon: 'people',
    category: 'PEOPLE',
    directInputSchema: amount('OUTFLOW', 400_000),
    effectSchemas: [qualitative('피크타임 대응')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['hire-part-timer'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'use-outsourcing',
    title: '외주 활용',
    icon: 'people',
    category: 'PEOPLE',
    directInputSchema: amount('OUTFLOW', 300_000),
    effectSchemas: [qualitative('고정비 없음')],
    scheduleSchema: asNeeded('일이 있는 달에만'),
    relatedPresetIds: [],
    conflictPresetIds: ['hire-staff'],
    contractNote: null,
  },

  /* ── 매장 · 설비 ───────────────────────────────────────── */
  {
    presetId: 'buy-coffee-machine',
    title: '커피머신 구매',
    icon: 'store',
    category: 'STORE',
    directInputSchema: amount('OUTFLOW', 5_000_000),
    effectSchemas: [rate('회전율 +12%', 12, 'INFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['hire-staff'],
    conflictPresetIds: ['rent-equipment'],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'rent-equipment',
    title: '장비 렌탈',
    icon: 'store',
    category: 'STORE',
    directInputSchema: amount('OUTFLOW', 350_000),
    effectSchemas: [qualitative('초기비용 없음')],
    scheduleSchema: monthly(),
    relatedPresetIds: [],
    conflictPresetIds: ['buy-coffee-machine'],
    contractNote: null,
  },
  {
    presetId: 'interior-renovation',
    title: '인테리어 공사',
    icon: 'store',
    category: 'STORE',
    directInputSchema: amount('OUTFLOW', 8_000_000),
    effectSchemas: [rate('객단가 +6%', 6, 'INFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['launch-new-menu'],
    conflictPresetIds: ['expand-store'],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'expand-store',
    title: '매장 확장 · 이전',
    icon: 'store',
    category: 'STORE',
    directInputSchema: amount('OUTFLOW', 20_000_000),
    effectSchemas: [rate('좌석 +40%', 40, 'INFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['hire-staff'],
    conflictPresetIds: ['interior-renovation'],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'maintenance',
    title: '리모델링 · 유지보수',
    icon: 'store',
    category: 'STORE',
    directInputSchema: amount('OUTFLOW', 3_000_000),
    effectSchemas: [qualitative('고장 위험 감소')],
    scheduleSchema: monthly(),
    relatedPresetIds: [],
    conflictPresetIds: [],
    contractNote: null,
  },

  /* ── 판매 · 마케팅 ─────────────────────────────────────── */
  {
    presetId: 'run-ads',
    title: '광고비 집행',
    icon: 'megaphone',
    category: 'MARKETING',
    directInputSchema: amount('OUTFLOW', 1_000_000),
    effectSchemas: [rate('신규 고객 +15%', 15, 'INFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['hire-staff', 'join-delivery-app'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'join-delivery-app',
    title: '배달앱 입점',
    icon: 'megaphone',
    category: 'MARKETING',
    directInputSchema: amount('INFLOW', 1_800_000),
    effectSchemas: [rate('매출 +18%', 18, 'INFLOW'), rate('수수료 12%', 12, 'OUTFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['run-ads'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'launch-new-menu',
    title: '신메뉴 출시',
    icon: 'megaphone',
    category: 'MARKETING',
    directInputSchema: amount('OUTFLOW', 800_000),
    effectSchemas: [rate('매출 +7%', 7, 'INFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['run-ads', 'raise-price'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'raise-price',
    title: '가격 인상',
    icon: 'megaphone',
    category: 'MARKETING',
    directInputSchema: amount('INFLOW', 760_000),
    effectSchemas: [rate('매출 +5%', 5, 'INFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['launch-new-menu'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'membership-coupon',
    title: '멤버십 · 쿠폰',
    icon: 'megaphone',
    category: 'MARKETING',
    directInputSchema: amount('OUTFLOW', 200_000),
    effectSchemas: [rate('재방문 +9%', 9, 'INFLOW')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['launch-new-menu'],
    conflictPresetIds: ['raise-price'],
    contractNote: null,
  },

  /* ── 자금 · 고정비 ─────────────────────────────────────── */
  {
    presetId: 'repay-loan',
    title: '대출 상환',
    icon: 'money',
    category: 'FINANCE',
    directInputSchema: amount('OUTFLOW', 3_000_000),
    effectSchemas: [qualitative('이자 부담 감소')],
    scheduleSchema: oneTime(),
    relatedPresetIds: [],
    conflictPresetIds: ['take-loan'],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'take-loan',
    title: '추가 대출',
    icon: 'money',
    category: 'FINANCE',
    directInputSchema: amount('INFLOW', 10_000_000),
    effectSchemas: [direct('월 -45만원 상환', 450_000, 'OUTFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['buy-coffee-machine'],
    conflictPresetIds: ['repay-loan'],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'renegotiate-rent',
    title: '임대료 재계약',
    icon: 'money',
    category: 'FINANCE',
    directInputSchema: amount('OUTFLOW', 200_000),
    effectSchemas: [qualitative('2년 고정')],
    scheduleSchema: monthly(),
    relatedPresetIds: [],
    conflictPresetIds: ['expand-store'],
    contractNote: REVERSED_NOTE,
  },
  {
    presetId: 'tidy-insurance-tax',
    title: '보험 · 세금 정리',
    icon: 'money',
    category: 'FINANCE',
    directInputSchema: amount('OUTFLOW', 120_000),
    effectSchemas: [qualitative('연말 부담 감소')],
    scheduleSchema: monthly(),
    relatedPresetIds: [],
    conflictPresetIds: [],
    contractNote: REVERSED_NOTE,
  },

  /* ── 공급 · 운영 ───────────────────────────────────────── */
  {
    presetId: 'change-supplier',
    title: '원재료 거래처 변경',
    icon: 'box',
    category: 'SUPPLY',
    directInputSchema: amount('OUTFLOW', 450_000),
    effectSchemas: [rate('원가 -8%', 8, 'INFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['bulk-purchase'],
    conflictPresetIds: [],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'bulk-purchase',
    title: '대량 선구매',
    icon: 'box',
    category: 'SUPPLY',
    directInputSchema: amount('OUTFLOW', 4_000_000),
    effectSchemas: [rate('원가 -12%', 12, 'INFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['change-supplier', 'improve-inventory'],
    conflictPresetIds: [],
    contractNote: ONE_TIME_NOTE,
  },
  {
    presetId: 'improve-inventory',
    title: '재고 관리 개선',
    icon: 'box',
    category: 'SUPPLY',
    directInputSchema: amount('OUTFLOW', 500_000),
    effectSchemas: [rate('폐기 -30%', 30, 'INFLOW')],
    scheduleSchema: oneTime(),
    relatedPresetIds: ['bulk-purchase'],
    conflictPresetIds: [],
    contractNote: ONE_TIME_NOTE,
  },

  /* ── 외부 변화 ─────────────────────────────────────────── */
  {
    presetId: 'material-price-rise',
    title: '원재료비 상승',
    icon: 'megaphone',
    category: 'EXTERNAL',
    directInputSchema: amount('OUTFLOW', 700_000),
    effectSchemas: [qualitative('통제 불가')],
    scheduleSchema: monthly(),
    relatedPresetIds: ['raise-price', 'change-supplier'],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'settlement-delay',
    title: '정산 지연',
    icon: 'box',
    category: 'EXTERNAL',
    directInputSchema: noAmount(),
    effectSchemas: [qualitative('입금이 3일 늦어져요')],
    scheduleSchema: asNeeded('지연된 기간만'),
    relatedPresetIds: [],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'revenue-drop',
    title: '매출 급감',
    icon: 'megaphone',
    category: 'EXTERNAL',
    directInputSchema: amount('OUTFLOW', 2_300_000),
    effectSchemas: [qualitative('비수기 · 경기')],
    scheduleSchema: monthly(),
    relatedPresetIds: [],
    conflictPresetIds: [],
    contractNote: null,
  },
  {
    presetId: 'sudden-expense',
    title: '돌발 지출',
    icon: 'bolt',
    category: 'EXTERNAL',
    directInputSchema: amount('OUTFLOW', 1_000_000),
    effectSchemas: [qualitative('수리 · 사고')],
    scheduleSchema: timesPerYear(2),
    relatedPresetIds: ['maintenance'],
    conflictPresetIds: [],
    contractNote: ONE_TIME_NOTE,
  },
]

const byId = new Map(CARD_PRESETS.map((preset) => [preset.presetId, preset]))

/** 이름이 아니라 `presetId` 로 찾는다. 없으면 `undefined` 다. */
export const findCardPreset = (presetId: string): CardPreset | undefined => byId.get(presetId)

/** 카테고리 하나의 프리셋. `null` 이면 전체다. */
export const listCardPresets = (category: CardCategory['code'] | null): CardPreset[] =>
  category === null ? [...CARD_PRESETS] : CARD_PRESETS.filter((p) => p.category === category)
