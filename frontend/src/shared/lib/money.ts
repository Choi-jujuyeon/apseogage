/**
 * 금액 표시 유틸.
 *
 * 모든 금액은 원 단위 정수다 (FR-NORM-003).
 * 프론트는 표시만 담당하고 금액 연산을 하지 않는다 — 계산의 Single Source of Truth 는
 * Backend Simulation Engine 이다 (NFR-001, CLAUDE.md 7).
 */

/** 원 단위 정수를 한국 통화 표기로. 소수점을 만들지 않는다. */
export function formatWon(amount: number): string {
  if (!Number.isInteger(amount)) {
    throw new Error(`금액은 원 단위 정수여야 합니다: ${amount}`)
  }
  return `${new Intl.NumberFormat('ko-KR').format(amount)}원`
}

/** 부호를 명시해야 하는 증감 표시용. */
export function formatWonDelta(amount: number): string {
  if (!Number.isInteger(amount)) {
    throw new Error(`금액은 원 단위 정수여야 합니다: ${amount}`)
  }
  const sign = amount > 0 ? '+' : ''
  return `${sign}${new Intl.NumberFormat('ko-KR').format(amount)}원`
}
