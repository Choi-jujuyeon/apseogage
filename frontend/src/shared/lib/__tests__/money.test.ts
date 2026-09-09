import { describe, expect, it } from 'vitest'
import { formatWon, formatWonDelta } from '../money'

describe('formatWon', () => {
  it('원 단위 정수를 천단위 구분해 표시한다', () => {
    expect(formatWon(1234567)).toBe('1,234,567원')
    expect(formatWon(0)).toBe('0원')
    expect(formatWon(-500000)).toBe('-500,000원')
  })

  it('소수를 받으면 거부한다 — 금액은 원 단위 정수다 (FR-NORM-003)', () => {
    expect(() => formatWon(1000.5)).toThrow()
  })

  it('큰 금액도 정확히 표시한다 (2^53 이내는 안전)', () => {
    expect(formatWon(9_007_199_254_740_991)).toBe('9,007,199,254,740,991원')
  })
})

describe('formatWonDelta', () => {
  it('증가에는 + 를 붙인다', () => {
    expect(formatWonDelta(30000)).toBe('+30,000원')
  })

  it('감소는 그대로 음수로 표시한다', () => {
    expect(formatWonDelta(-30000)).toBe('-30,000원')
  })
})
