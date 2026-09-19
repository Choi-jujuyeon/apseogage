import type { Alert, AlertDetail } from './api'
export const won = (value: number) => value.toLocaleString('ko-KR') + '원'
export const percent = (value: number) => `${value > 0 ? '+' : ''}${Math.round(value * 1000) / 10}%`
export const alertDate = (value: string) =>
  new Date(value).toLocaleString('ko-KR', {
    month: 'numeric',
    day: 'numeric',
    hour: '2-digit',
    minute: '2-digit',
  })
export const severityLabel = (value: Alert['severity']) =>
  value === 'CRITICAL' ? '긴급' : value === 'WARNING' ? '중요' : '참고'
export const metricLabel = (value: string) =>
  ({
    VERDICT: '판정',
    MINIMUM_MONTH_END_BALANCE: '최저 월말 잔액',
    CASH_GAP: '현금 부족 월',
    SALES_AMOUNT: '매출',
    MATERIAL_COST_RATIO: '재료비 비중',
    SETTLEMENT_AMOUNT: '정산 금액',
    SETTLEMENT_DELAY_DAYS: '정산 지연',
    RECURRING_COST: '고정비',
    EXPENSE_AMOUNT: '지출 금액',
    NET_CASHFLOW: '순현금흐름',
  })[value] ?? value
export function sourceValue(value: string | number | null, unit: string) {
  if (value === null) return '없음'
  if (unit === 'VERDICT')
    return (
      { SAFE: '안전', RESERVE_BREACH: '목표 잔액 미달', CASH_GAP: '현금 부족' }[String(value)] ??
      String(value)
    )
  if (typeof value === 'number' && unit === 'DAYS') return `${value}일`
  return typeof value === 'number' && unit === 'KRW'
    ? won(value)
    : typeof value === 'number' && unit === 'RATIO'
      ? percent(value)
      : String(value)
}
export function targetMessage(ref: AlertDetail['relatedRef']) {
  if (!ref) return '연결된 대상이 없어요.'
  if (ref.available === false) return '관련 대상을 더 이상 확인할 수 없어요.'
  return ref.type === 'SIMULATION_RESULT'
    ? '관련 결과 상세 연결을 준비하고 있어요.'
    : '관련 대상 상세 연결을 준비하고 있어요.'
}

export function ruleValue(metric: string, value: string | number, unit: string) {
  if (unit === 'RATIO' && metric === 'MATERIAL_COST_RATIO') return `${percent(Number(value))}p`
  if (unit === 'RATIO' && metric === 'EXPENSE_AMOUNT') return `${value}배`
  return sourceValue(value, unit)
}
