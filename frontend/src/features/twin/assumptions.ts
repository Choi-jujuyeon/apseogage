import type { components } from '@/shared/api'
import { ExactDecimal, decimal, percent, percentageText } from './decimal'

type S = components['schemas']
export type ApprovedPayment = S['TwinApprovedPayment']
export type ApprovedAssumptions = Omit<
  S['TwinBaselineAssumptions'],
  'revenue' | 'costs' | 'receipts' | 'taxReserveAmount' | 'otherPayments'
> & {
  otherPayments: ApprovedPayment[]
  revenue: Omit<S['TwinApprovedRevenue'], 'monthlyGrowthRate' | 'seasonality'> & {
    monthlyGrowthRate?: ExactDecimal | null
    seasonality: Record<string, ExactDecimal>
  }
  costs: (Omit<S['TwinApprovedCost'], 'rate' | 'amount' | 'replacesRecurringPatternId'> & {
    rate?: ExactDecimal | null
    amount?: number | null
    replacesRecurringPatternId?: string | null
  })[]
  receipts: (Omit<S['TwinApprovedReceipt'], 'share' | 'feeRate'> & {
    share: ExactDecimal
    feeRate: ExactDecimal
  })[]
  taxReserveAmount?: number | null
}
export type CostDraft = Omit<
  ApprovedAssumptions['costs'][number],
  'amount' | 'rate' | 'paymentDay' | 'paymentMonthOffset'
> & {
  amount: string
  rate: string
  paymentDay: string
  paymentMonthOffset: string
}
export type ReceiptDraft = { id: string; share: string; delayDays: string; feeRate: string }
export type PaymentDraft = Omit<ApprovedPayment, 'amount'> & { amount: string }
export interface AssumptionDraft {
  effectiveFrom: string
  effectiveTo: string
  growth: string
  partial: boolean
  seasonality: Record<string, string>
  closedDates: string
  remainingRevenue: string
  currentDayDate: string
  costs: CostDraft[]
  receipts: ReceiptDraft[]
  payments: PaymentDraft[]
  confirmations: S['TwinApprovalConfirmations']
  taxReserve: string
}
const text = (v: number | null | undefined) => (v == null ? '' : String(v))
export function createDraft(baseDate: string, saved?: ApprovedAssumptions | null): AssumptionDraft {
  const [year, month] = baseDate.split('-').map(Number)
  const effectiveFrom = `${baseDate.slice(0, 7)}-01`
  const effectiveTo = new Date(Date.UTC(year!, month! + 11, 0)).toISOString().slice(0, 10)
  return {
    effectiveFrom: saved?.effectiveFrom ?? effectiveFrom,
    effectiveTo: saved?.effectiveTo ?? effectiveTo,
    growth: percentageText(saved?.revenue.monthlyGrowthRate),
    partial: saved?.revenue.acceptedPartialHistory ?? false,
    seasonality: Object.fromEntries(
      Object.entries(saved?.revenue.seasonality ?? {}).map(([k, v]) => [k, v.text]),
    ),
    closedDates: saved?.revenue.confirmedClosedDates.join(', ') ?? '',
    remainingRevenue: text(saved?.revenue.currentDay?.remainingRevenue),
    currentDayDate: saved?.revenue.currentDay?.date ?? baseDate,
    costs:
      saved?.costs.map((c) => ({
        ...c,
        amount: text(c.amount),
        rate: percentageText(c.rate),
        paymentDay: text(c.paymentDay),
        paymentMonthOffset: text(c.paymentMonthOffset),
      })) ?? [],
    receipts:
      saved?.receipts.map((r) => ({
        ...r,
        share: percentageText(r.share),
        feeRate: percentageText(r.feeRate),
        delayDays: text(r.delayDays),
      })) ?? [],
    payments: saved?.otherPayments.map((p) => ({ ...p, amount: text(p.amount) })) ?? [],
    confirmations: saved
      ? { ...saved.confirmations }
      : {
          operatingCosts: 'UNKNOWN',
          receipts: 'UNKNOWN',
          debtPayments: 'UNKNOWN',
          taxPayments: 'UNKNOWN',
          otherPayments: 'UNKNOWN',
          cashScope: 'UNKNOWN',
          reconciliation: 'UNKNOWN',
        },
    taxReserve: text(saved?.taxReserveAmount),
  }
}
function integer(text: string, label: string, max = Number.MAX_SAFE_INTEGER, min = 0): number {
  if (
    !/^\d+$/.test(text) ||
    !Number.isSafeInteger(Number(text)) ||
    Number(text) < min ||
    Number(text) > max
  )
    throw new Error(`${label}: ${min}~${max} 범위의 원 단위 정수를 입력해 주세요.`)
  return Number(text)
}
function rate(text: string, label: string, growth = false) {
  const value = percent(text)
  // percent() returns normalized decimal text (no exponent or trailing zeroes).
  // [0,1] is exactly 0, 0.<digits> or 1; (-1,0) is -0.<digits>.
  // Number coercion would collapse values adjacent to the inclusive/exclusive bounds.
  const nonnegativeUnitRate = /^(?:0(?:\.\d+)?|1)$/.test(value.text)
  const negativeGrowth = growth && /^-0\.\d+$/.test(value.text)
  if (!nonnegativeUnitRate && !negativeGrowth)
    throw new Error(`${label}: 허용 범위를 확인해 주세요.`)
  return value
}
function date(text: string) {
  if (
    !/^\d{4}-\d{2}-\d{2}$/.test(text) ||
    !Number.isFinite(Date.parse(text)) ||
    new Date(text).toISOString().slice(0, 10) !== text
  )
    throw new Error('유효한 날짜를 입력해 주세요.')
  return text
}
export function draftPayload(d: AssumptionDraft): {
  userConfirmed: true
  baselineAssumptions: ApprovedAssumptions
} {
  for (const payment of d.payments) {
    if (!payment.heldCardEvidenceKey) continue
    if (!payment.heldCardPaymentTreatment) throw new Error('보유 카드 근거의 처리 방식을 명시해 주세요.')
    if (payment.category !== 'OTHER' || payment.state !== 'PENDING' || payment.replacesSourceKey)
      throw new Error('보유 카드 근거는 확인한 기타 미지급 일정에만 연결할 수 있어요.')
    if (payment.heldCardPaymentTreatment === 'REPLACES_COST_OCCURRENCE' && !payment.replacesCostOccurrence)
      throw new Error('대체할 운영 비용과 발생 월을 선택해 주세요.')
    if (payment.heldCardPaymentTreatment === 'ADDITIONAL_OBLIGATION' && payment.replacesCostOccurrence)
      throw new Error('추가 의무에는 운영 비용 대체 대상을 지정할 수 없어요.')
  }
  const assumptions: ApprovedAssumptions = {
    schemaVersion: 1,
    effectiveFrom: date(d.effectiveFrom),
    effectiveTo: date(d.effectiveTo),
    revenue: {
      sourceScope: 'POS_ONLY',
      acceptedPartialHistory: d.partial,
      monthlyGrowthRate: d.growth === '' ? null : rate(d.growth, '성장률', true),
      seasonality: Object.fromEntries(
        Object.entries(d.seasonality)
          .filter(([, v]) => v !== '')
          .map(([k, v]) => {
            if (!/^\d+(?:\.\d{1,36})?$/.test(v))
              throw new Error('계절 배수는 소수점 이하 36자리까지 입력해 주세요.')
            return [k, decimal(v)]
          }),
      ),
      confirmedClosedDates: d.closedDates
        .split(',')
        .map((s) => s.trim())
        .filter(Boolean)
        .map(date),
      ...(d.remainingRevenue === ''
        ? {}
        : {
            currentDay: {
              date: date(d.currentDayDate),
              remainingRevenue: integer(d.remainingRevenue, '당일 남은 매출'),
            },
          }),
    },
    costs: d.costs.map((c) => ({
      ...c,
      amount: c.driver === 'FIXED' ? integer(c.amount, '월 고정 금액') : null,
      rate: c.driver === 'REVENUE' ? rate(c.rate, '매출 대비 비용률') : null,
      effectiveFrom: date(c.effectiveFrom),
      effectiveTo: date(c.effectiveTo),
      paymentDay: integer(c.paymentDay, '지급일', 31, 1),
      paymentMonthOffset: integer(c.paymentMonthOffset, '지급 월 지연', 12),
    })),
    receipts: d.receipts.map((r) => ({
      ...r,
      share: rate(r.share, '정산 비중'),
      feeRate: rate(r.feeRate, '정산 수수료율'),
      delayDays: integer(r.delayDays, '입금 지연일', 366),
    })),
    otherPayments: d.payments.map((p) => ({
      ...p,
      amount: integer(p.amount, '지급 금액'),
      dueDate: date(p.dueDate),
    })),
    confirmations: { ...d.confirmations },
    taxReserveAmount: d.taxReserve === '' ? null : integer(d.taxReserve, '세금 준비금'),
  }
  const counts = {
    operatingCosts: assumptions.costs.length,
    receipts: assumptions.receipts.length,
    debtPayments: assumptions.otherPayments.filter((p) => p.category === 'LOAN').length,
    taxPayments: assumptions.otherPayments.filter((p) => p.category === 'TAX').length,
    otherPayments: assumptions.otherPayments.filter((p) => p.category === 'OTHER').length,
  }
  for (const [key, count] of Object.entries(counts)) {
    const confirmation = assumptions.confirmations[key as keyof typeof counts]
    if ((confirmation === 'NONE' && count > 0) || (confirmation === 'CONFIRMED' && count === 0))
      throw new Error('항목 있음/없음 확인과 입력 목록이 일치해야 해요.')
  }
  return { userConfirmed: true, baselineAssumptions: assumptions }
}
