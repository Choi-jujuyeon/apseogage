import { twinApi } from './api'
import type { DiagnosticCategory, TwinScope } from './model'
import {
  transactionCategories,
  type TransactionCategory,
} from '@/features/transaction-review/model'

export function averageDifference(
  value: number | null | undefined,
  average: number | null | undefined,
) {
  if (value == null || average == null) return null
  const difference = value - average
  return Number.isSafeInteger(difference) ? difference : null
}

/** Read all pages from one immutable analysis; never chart an incomplete page set. */
export async function loadMonthCosts(
  scope: TwinScope,
  version: number,
  month: string,
  signal: AbortSignal,
) {
  const first = await twinApi.month(scope, version, month, 'OUT', 1, signal, 100)
  const rows = new Map<TransactionCategory, DiagnosticCategory>()
  let count = 0,
    total = 0
  if (
    !Number.isSafeInteger(first.totalPages) ||
    first.totalPages < 0 ||
    !Number.isSafeInteger(first.totalElements) ||
    first.totalElements < 0
  )
    throw new Error('지출 집계의 페이지를 확인하지 못했어요.')
  for (let page = 1; page <= Math.max(1, first.totalPages); page++) {
    signal.throwIfAborted()
    const part =
      page === 1 ? first : await twinApi.month(scope, version, month, 'OUT', page, signal, 100)
    if (
      part.asOf !== first.asOf ||
      part.totalPages !== first.totalPages ||
      part.totalElements !== first.totalElements ||
      part.summary.cashOut !== first.summary.cashOut
    )
      throw new Error('지출 집계의 기준이 일치하지 않아요.')
    for (const item of part.items) {
      if (item.direction !== 'OUT' || !Number.isSafeInteger(item.amount) || item.amount < 0)
        throw new Error('지출 금액을 확인하지 못했어요.')
      const category = transactionCategories.includes(item.category as TransactionCategory)
        ? (item.category as TransactionCategory)
        : 'UNKNOWN'
      const row = rows.get(category) ?? { category, monthlyAverage: 0, transactionCount: 0 }
      row.monthlyAverage += item.amount
      row.transactionCount++
      rows.set(category, row)
      total += item.amount
      count++
      if (!Number.isSafeInteger(total)) throw new Error('지출 합계가 표시 범위를 넘었어요.')
    }
  }
  if (count !== first.totalElements || total !== first.summary.cashOut)
    throw new Error('전체 지출 내역을 확인하지 못했어요. 다시 불러와 주세요.')
  return { rows: [...rows.values()].sort((a, b) => b.monthlyAverage - a.monthlyAverage), total }
}
