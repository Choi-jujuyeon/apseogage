import type { components } from '@/shared/api'

export interface TwinScope {
  userId: string
  businessId: string
  storeId: string
}
export type Twin = components['schemas']['TwinViewResponse']
export type Baseline = components['schemas']['TwinBaselineResponse']
export type TwinJob = components['schemas']['TwinJobResponse']
export const twinScopeKey = (scope: TwinScope) =>
  JSON.stringify([scope.userId, scope.businessId, scope.storeId])
export const money = (value: number | null | undefined) =>
  value == null ? '자료 부족' : `${value.toLocaleString('ko-KR')}원`
export function validVersion(value: unknown): value is number {
  return typeof value === 'number' && Number.isSafeInteger(value) && value > 0
}
export function requireMoney(value: unknown) {
  if (value !== null && (typeof value !== 'number' || !Number.isSafeInteger(value)))
    throw new Error('올바른 금액을 확인할 수 없어요.')
}
function amounts(row: object, keys: string[]) {
  for (const key of keys) requireMoney((row as Record<string, unknown>)[key])
}
function checkedScope(value: Twin | Baseline, scope: TwinScope, version?: number) {
  if (
    !value ||
    value.businessId !== scope.businessId ||
    value.storeId !== scope.storeId ||
    !validVersion(value.twinVersion) ||
    (version !== undefined && value.twinVersion !== version) ||
    typeof value.simulationReady !== 'boolean' ||
    !['INCOMPLETE', 'AVAILABLE', 'COMPLETE'].includes(value.availability ?? '')
  )
    throw new Error('분석 기준을 확인할 수 없어요.')
}
export function checkedTwin(value: Twin, scope: TwinScope, version?: number): Twin {
  checkedScope(value, scope, version)
  amounts(value, ['currentCash'])
  const d = value.diagnostic
  if (!d || !Array.isArray(d.analyzedMonths) || !Array.isArray(d.completedComparisonMonths))
    throw new Error('분석 근거가 없어요.')
  amounts(d, [
    'actualCashIn',
    'actualCashOut',
    'actualNetCashFlow',
    'monthlyAverageCashIn',
    'monthlyAverageCashOut',
    'currentCashBalance',
    'remainingFixedCost',
    'taxReserve',
    'availableCash',
  ])
  for (const row of [...d.analyzedMonths, ...d.completedComparisonMonths])
    amounts(row, ['cashIn', 'cashOut', 'netCashFlow'])
  return value
}
export function checkedBaseline(value: Baseline, scope: TwinScope, version: number): Baseline {
  checkedScope(value, scope, version)
  if (
    !Array.isArray(value.monthly) ||
    value.monthly.length !== 12 ||
    !/^\d{4}-\d{2}$/.test(value.baseMonth ?? '')
  )
    throw new Error('예상 기간을 확인할 수 없어요.')
  const [year, month] = value.baseMonth!.split('-').map(Number)
  value.monthly.forEach((row, i) => {
    const date = new Date(Date.UTC(year!, month! - 1 + i, 1))
    if (row.month !== date.toISOString().slice(0, 7))
      throw new Error('예상 기간을 확인할 수 없어요.')
    amounts(row, ['revenue', 'cost', 'cashIn', 'cashOut', 'netCashFlow', 'endingBalance'])
  })
  if (!value.summary || !value.currentMonthBasis) throw new Error('예상 근거가 없어요.')
  amounts(value.summary, ['endingBalance'])
  amounts(value, ['minimumReserveAmount'])
  amounts(value.currentMonthBasis, [
    'monthStartBalance',
    'actualCashIn',
    'actualCashOut',
    'expectedCashIn',
    'expectedCashOut',
  ])
  for (const row of value.costComponents ?? []) amounts(row, ['amount'])
  for (const row of value.baselineOperatingExpenseMonthly ?? []) amounts(row, ['amount'])
  return value
}
