import { formatWon, formatWonDelta } from '../../lib/money'

export interface MoneyProps {
  /** 원 단위 정수 */
  amount: number
  /** 증감 표시(+/-)가 필요한 경우 */
  delta?: boolean
}

/** 금액 표시 전용. 계산하지 않는다. */
export function Money({ amount, delta = false }: MoneyProps) {
  return (
    <span data-testid="money" className="tabular-nums">
      {delta ? formatWonDelta(amount) : formatWon(amount)}
    </span>
  )
}
