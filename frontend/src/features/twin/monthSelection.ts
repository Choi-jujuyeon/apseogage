import { validVersion, type TwinScope } from './model'
export interface MonthCursor {
  scope: TwinScope
  version: number
  month: string
}
export function monthDetailHash(cursor: MonthCursor): string {
  return (
    '#month-detail?' +
    new URLSearchParams({
      user: cursor.scope.userId,
      business: cursor.scope.businessId,
      store: cursor.scope.storeId,
      version: String(cursor.version),
      month: cursor.month,
    })
  )
}
export function readMonthCursor(hash: string): MonthCursor | undefined {
  if (!hash.startsWith('#month-detail?')) return
  const params = new URLSearchParams(hash.slice(hash.indexOf('?') + 1))
  const userId = params.get('user'),
    businessId = params.get('business'),
    storeId = params.get('store')
  const version = Number(params.get('version')),
    month = params.get('month')
  if (
    !userId ||
    !businessId ||
    !storeId ||
    !validVersion(version) ||
    !month ||
    !/^\d{4}-(0[1-9]|1[0-2])$/.test(month)
  )
    return
  return { scope: { userId, businessId, storeId }, version, month }
}
